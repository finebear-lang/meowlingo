package com.meowlingo.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

private enum class RecState { Idle, Recording, Stopping }

private val RequiredPermissions = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.RECORD_AUDIO,
)

private const val MAX_RECORD_MS = 10_000L

@Composable
fun CaptureRoute(
    notice: String?,
    onAnalyze: (Uri, String) -> Unit,
) {
    val context = LocalContext.current
    var hasPermissions by remember { mutableStateOf(hasRequiredPermissions(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermissions = hasRequiredPermissions(context)
    }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onAnalyze(uri, "相册视频")
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermissions = hasRequiredPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CaptureScreen(
        hasPermissions = hasPermissions,
        onRequestPermissions = { permissionLauncher.launch(RequiredPermissions) },
        onOpenSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            )
            context.startActivity(intent)
        },
        onPickVideo = { galleryLauncher.launch("video/*") },
        onAnalyze = onAnalyze,
        notice = notice,
    )
}

@Composable
fun CaptureScreen(
    hasPermissions: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickVideo: () -> Unit,
    onAnalyze: (Uri, String) -> Unit,
    notice: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currentOnAnalyze by rememberUpdatedState(onAnalyze)
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var recordingState by remember { mutableStateOf(RecState.Idle) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var discardNext by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }

    fun stopRecording() {
        if (recordingState == RecState.Recording) {
            recordingState = RecState.Stopping
            recording?.stop()
        }
    }

    fun discardRecording() {
        discardNext = true
        recordingState = RecState.Idle
        elapsedMs = 0L
        recording?.close()
        recording = null
    }

    BackHandler(enabled = recordingState != RecState.Idle) {
        discardRecording()
    }

    LaunchedEffect(recordingState) {
        if (recordingState == RecState.Recording) {
            val started = SystemClock.elapsedRealtime()
            while (isActive) {
                elapsedMs = SystemClock.elapsedRealtime() - started
                if (elapsedMs >= MAX_RECORD_MS) {
                    elapsedMs = MAX_RECORD_MS
                    stopRecording()
                    break
                }
                delay(60)
            }
        }
    }

    fun startRecording() {
        if (recordingState != RecState.Idle) return
        val capture = videoCapture ?: return
        val file = File(context.cacheDir, "meow-${System.currentTimeMillis()}.mp4")
        val options = FileOutputOptions.Builder(file).build()
        val pending = try {
            capture.output.prepareRecording(context, options).withAudioEnabled()
        } catch (t: Throwable) {
            cameraError = "无法开始录制：${t.message ?: "未知错误"}"
            return
        }
        discardNext = false
        elapsedMs = 0L
        recordingState = RecState.Recording
        recording = pending.start(mainExecutor) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording = null
                recordingState = RecState.Idle
                elapsedMs = 0L
                if (discardNext) {
                    discardNext = false
                    file.delete()
                } else if (event.hasError()) {
                    cameraError = "录制失败（错误码 ${event.error}）"
                } else {
                    currentOnAnalyze(Uri.fromFile(file), "本机拍摄")
                }
            }
        }
    }

    fun onRecordClick() {
        when (recordingState) {
            RecState.Idle -> startRecording()
            RecState.Recording -> stopRecording()
            RecState.Stopping -> Unit
        }
    }

    HudBackground(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                MeowLogo(Modifier.size(38.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "喵译",
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        color = Ink.Text,
                    )
                    Text(
                        text = "MEOWLINGO · ON-DEVICE",
                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                        color = Ink.TextFaint,
                    )
                }
                Pill("本地 · 不上传")
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "拍一段，听听它在说什么",
                style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                color = Ink.Text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "声音、表情、嘴型一起看，全在本机分析",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = Ink.TextDim,
            )
            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Ink.BgDeep)
                    .border(1.dp, Ink.LineBright, RoundedCornerShape(28.dp))
            ) {
                if (hasPermissions) {
                    CameraPreviewLayer(
                        onCaptureReady = { videoCapture = it },
                        onError = { cameraError = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (cameraError != null) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cameraError ?: "",
                                color = Ink.Amber,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp),
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    CameraHudOverlay(recordingState, elapsedMs, modifier = Modifier.fillMaxSize())
                } else {
                    PermissionPanel(
                        onRequest = onRequestPermissions,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (notice != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = notice,
                    color = Ink.Amber,
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.Amber.copy(alpha = 0.08f))
                        .border(1.dp, Ink.Amber.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedButton(
                    onClick = onPickVideo,
                    enabled = recordingState == RecState.Idle,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Ink.LineBright),
                ) {
                    Text("相册", color = Ink.Text)
                }
                RecordButton(
                    state = recordingState,
                    enabled = hasPermissions && videoCapture != null,
                    onClick = { onRecordClick() },
                )
                OutlinedButton(
                    onClick = { showHelp = true },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Ink.LineBright),
                ) {
                    Text("玩法", color = Ink.Text)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = when (recordingState) {
                    RecState.Idle ->
                        if (hasPermissions && videoCapture != null) "轻点圆钮开始，最多 10 秒"
                        else if (hasPermissions) "正在准备相机…" else "先允许相机和麦克风，或从相册选一段"
                    RecState.Recording -> "再点一下结束，最多 10 秒"
                    RecState.Stopping -> "正在保存视频…"
                },
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = Ink.TextDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "靠近一点 · 环境安静 · 3–10 秒 · 让猫脸和嘴都在画面里",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = Ink.TextFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "免责声明：娱乐向实验，不代表真的能翻译准确；全部在本机分析。",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Ink.TextFaint,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = Ink.PanelHigh,
            titleContentColor = Ink.Text,
            textContentColor = Ink.TextDim,
            title = { Text("怎么玩 / 怎么算", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(Copy.METHOD)
                    Spacer(Modifier.height(10.dp))
                    Text("拍的时候：靠近一点、环境安静、让猫脸和嘴都在画面里；最多录 10 秒，导入的视频只看前 15 秒。")
                    Spacer(Modifier.height(10.dp))
                    Text(Copy.DISCLAIMER, color = Ink.Amber)
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text("知道了", color = Ink.Cyan)
                }
            },
        )
    }
}

@Composable
private fun CameraPreviewLayer(
    onCaptureReady: (VideoCapture<Recorder>?) -> Unit,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val currentOnCaptureReady by rememberUpdatedState(onCaptureReady)
    val currentOnError by rememberUpdatedState(onError)

    LaunchedEffect(lifecycleOwner) {
        currentOnCaptureReady(null)
        currentOnError(null)
        val provider = try {
            awaitCameraProvider(context)
        } catch (t: Throwable) {
            currentOnError("相机初始化失败：${t.message ?: "未知错误"}")
            return@LaunchedEffect
        }
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    Quality.HD,
                    FallbackStrategy.higherQualityOrLowerThan(Quality.HD),
                )
            )
            .build()
        val capture = VideoCapture.withOutput(recorder)
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider(previewView.surfaceProvider)
        val selector = if (runCatching { provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(false)) {
            CameraSelector.DEFAULT_BACK_CAMERA
        } else {
            CameraSelector.DEFAULT_FRONT_CAMERA
        }
        try {
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
            currentOnCaptureReady(capture)
        } catch (t: Throwable) {
            currentOnError("相机不可用：${t.message ?: "未知错误"}")
            return@LaunchedEffect
        }
        try {
            kotlinx.coroutines.awaitCancellation()
        } finally {
            currentOnCaptureReady(null)
            runCatching { provider.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

@Composable
private fun RecordButton(
    state: RecState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = CircleShape
    val active = state == RecState.Recording
    val clickableModifier = if (enabled) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = Modifier
            .size(82.dp)
            .clip(shape)
            .background(if (active) Ink.Red.copy(alpha = 0.10f) else Ink.Bg)
            .border(
                width = 2.dp,
                color = when {
                    !enabled -> Ink.Line
                    active -> Ink.Red
                    state == RecState.Stopping -> Ink.Amber
                    else -> Ink.Cyan
                },
                shape = shape,
            )
            .then(clickableModifier)
            .semantics {
                contentDescription = when (state) {
                    RecState.Idle -> "开始拍摄"
                    RecState.Recording -> "停止拍摄"
                    RecState.Stopping -> "正在保存"
                }
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            state == RecState.Stopping -> CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.dp,
                color = Ink.Amber,
            )
            active -> Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ink.Red)
            )
            else -> Box(
                Modifier
                    .size(54.dp)
                    .clip(shape)
                    .background(if (enabled) Ink.Red else Ink.TextFaint)
            )
        }
    }
}

@Composable
private fun CameraHudOverlay(
    state: RecState,
    elapsedMs: Long,
    modifier: Modifier = Modifier,
) {
    val recording = state == RecState.Recording
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = size.width * 0.085f
            val top = size.height * 0.055f
            val bottom = size.height * 0.945f
            val len = 26.dp.toPx()
            val stroke = 2.dp.toPx()
            val color = if (recording) Ink.Red.copy(alpha = 0.9f) else Ink.Cyan.copy(alpha = 0.68f)
            val left = inset
            val right = size.width - inset
            // 四角取景框
            drawLine(color, Offset(left, top), Offset(left + len, top), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(left, top), Offset(left, top + len), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(right, top), Offset(right - len, top), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(right, top), Offset(right, top + len), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(left, bottom), Offset(left + len, bottom), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(left, bottom), Offset(left, bottom - len), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(right, bottom), Offset(right - len, bottom), stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(right, bottom), Offset(right, bottom - len), stroke, cap = StrokeCap.Round)
            // 中心十字
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawLine(color.copy(alpha = 0.35f), Offset(cx - 10.dp.toPx(), cy), Offset(cx + 10.dp.toPx(), cy), 1.5.dp.toPx())
            drawLine(color.copy(alpha = 0.35f), Offset(cx, cy - 10.dp.toPx()), Offset(cx, cy + 10.dp.toPx()), 1.5.dp.toPx())
            if (recording) {
                drawRoundRect(
                    color = Ink.Red.copy(alpha = 0.5f),
                    style = Stroke(width = 2.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (recording) Ink.Red else Ink.Cyan)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = if (recording) "REC" else "SCAN · CAT",
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = if (recording) Ink.Red else Ink.Cyan,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (recording) {
                    String.format(Locale.US, "%.1f / %.0f s", elapsedMs / 1000f, MAX_RECORD_MS / 1000f)
                } else {
                    "LOCAL ONLY"
                },
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = Ink.Text.copy(alpha = 0.8f),
            )
        }
        if (state == RecState.Idle) {
            Text(
                text = "对准猫的脸 · 保持 3–10 秒",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = Ink.Text.copy(alpha = 0.82f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun PermissionPanel(
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MeowLogo(Modifier.size(64.dp))
            Spacer(Modifier.height(18.dp))
            Text(
                text = "需要相机和麦克风",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                color = Ink.Text,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "这样才能在应用里直接拍摄。视频只在本机分析，不会上传。",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                color = Ink.TextDim,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            PrimaryAction(
                text = "允许访问",
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth(0.78f),
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenSettings) {
                Text("去系统设置", color = Ink.Cyan)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "不想授权？也可以直接从相册选一段视频。",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = Ink.TextFaint,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MeowLogo(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.055f
        // 猫头轮廓
        val head = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.50f, h * 0.88f)
            cubicTo(w * 0.26f, h * 0.88f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.53f)
            cubicTo(w * 0.16f, h * 0.43f, w * 0.20f, h * 0.32f, w * 0.25f, h * 0.22f)
            lineTo(w * 0.42f, h * 0.38f)
            cubicTo(w * 0.47f, h * 0.36f, w * 0.53f, h * 0.36f, w * 0.58f, h * 0.38f)
            lineTo(w * 0.75f, h * 0.22f)
            cubicTo(w * 0.80f, h * 0.32f, w * 0.84f, h * 0.43f, w * 0.84f, h * 0.53f)
            cubicTo(w * 0.84f, h * 0.72f, w * 0.74f, h * 0.88f, w * 0.50f, h * 0.88f)
            close()
        }
        drawPath(
            path = head,
            color = Color(0xFF0A1520),
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
        drawCircle(Ink.Cyan, radius = w * 0.045f, center = Offset(w * 0.38f, h * 0.55f))
        drawCircle(Ink.Cyan, radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.55f))
        drawCircle(Ink.Amber, radius = w * 0.035f, center = Offset(w * 0.50f, h * 0.66f))
        drawLine(
            color = Ink.Cyan,
            start = Offset(w * 0.50f, h * 0.69f),
            end = Offset(w * 0.50f, h * 0.76f),
            strokeWidth = stroke * 0.7f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Ink.Cyan,
            start = Offset(w * 0.50f, h * 0.76f),
            end = Offset(w * 0.42f, h * 0.80f),
            strokeWidth = stroke * 0.7f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Ink.Cyan,
            start = Offset(w * 0.50f, h * 0.76f),
            end = Offset(w * 0.58f, h * 0.80f),
            strokeWidth = stroke * 0.7f,
            cap = StrokeCap.Round,
        )
        // 两侧声音波
        drawArc(
            color = Ink.Cyan.copy(alpha = 0.8f),
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(-w * 0.04f, h * 0.38f),
            size = Size(w * 0.22f, h * 0.28f),
            style = Stroke(width = stroke * 0.6f, cap = StrokeCap.Round),
        )
        drawArc(
            color = Ink.Cyan.copy(alpha = 0.8f),
            startAngle = 125f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.82f, h * 0.38f),
            size = Size(w * 0.22f, h * 0.28f),
            style = Stroke(width = stroke * 0.6f, cap = StrokeCap.Round),
        )
    }
}

private fun hasRequiredPermissions(context: Context): Boolean {
    return RequiredPermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
}

private suspend fun awaitCameraProvider(context: Context): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    continuation.resume(future.get())
                } catch (t: Throwable) {
                    continuation.resumeWithException(t)
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }
