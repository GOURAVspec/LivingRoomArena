package com.example.livingroomarena
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.Manifest
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.random.Random

@Composable
fun ArenaScreen(
    players: List<String>,
    durationSeconds: Int = 30,
    onEndMatch: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0E1A))
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Camera access is needed for Living Room Arena motion tracking.",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant Camera Permission")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onEndMatch) {
                Text("Back to Lobby", color = Color.White)
            }
        }
    } else {
        MotionTargetGame(
            players = players,
            durationSeconds = durationSeconds,
            onEndMatch = onEndMatch
        )
    }
}

@Composable
private fun MotionTargetGame(
    players: List<String>,
    durationSeconds: Int,
    onEndMatch: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var score by remember { mutableIntStateOf(0) }
    var combo by remember { mutableIntStateOf(1) }
    var targetsSmashed by remember { mutableIntStateOf(0) }
    var lastHitTimeMs by remember { mutableLongStateOf(0L) }
    var timeLeft by remember(durationSeconds) { mutableIntStateOf(durationSeconds) }
    var roundId by remember { mutableIntStateOf(0) }
    var targetNorm by remember { mutableStateOf(Offset(0.5f, 0.42f)) }
    var detectedWrists by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var skeletonPoints by remember { mutableStateOf<Map<Int, Offset>>(emptyMap()) }
    var isFrontCamera by remember { mutableStateOf(true) }

    val infiniteTransition = rememberInfiniteTransition(label = "targetPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                engine?.speak("Arena live! Smash the glowing targets!", TextToSpeech.QUEUE_FLUSH, null, "start")
            }
        }
        tts = engine
        onDispose {
            engine?.stop()
            engine?.shutdown()
        }
    }

    LaunchedEffect(roundId, durationSeconds) {
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        tts?.speak("Time is up! Final score $score", TextToSpeech.QUEUE_FLUSH, null, "end")
    }

    val poseDetector = remember {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
        PoseDetection.getClient(options)
    }

    DisposableEffect(poseDetector) {
        onDispose { poseDetector.close() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                val executor = Executors.newSingleThreadExecutor()
                var lastAnalyzedMs = 0L

                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(executor) { imageProxy ->
                        val now = System.currentTimeMillis()
                        if (now - lastAnalyzedMs >= 100L) {
                            lastAnalyzedMs = now
                            processMlKitFrame(
                                imageProxy = imageProxy,
                                poseDetector = poseDetector,
                                mirrorX = isFrontCamera
                            ) { wrists, landmarks ->
                                detectedWrists = wrists
                                skeletonPoints = landmarks

                                if (timeLeft > 0 && wrists.any { hypot(it.x - targetNorm.x, it.y - targetNorm.y) < 0.14f }) {
                                    val hitNow = System.currentTimeMillis()
                                    combo = if (hitNow - lastHitTimeMs < 2500L) (combo + 1).coerceAtMost(5) else 1
                                    lastHitTimeMs = hitNow
                                    targetsSmashed++
                                    score += 10 * combo

                                    targetNorm = Offset(
                                        x = Random.nextFloat() * 0.6f + 0.2f,
                                        y = Random.nextFloat() * 0.5f + 0.22f
                                    )
                                    tts?.speak(if (combo > 1) "${combo}x Combo!" else "Smash!", TextToSpeech.QUEUE_FLUSH, null, "hit")
                                }
                            }
                        } else {
                            imageProxy.close()
                        }
                    }

                    val cameraSelector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        isFrontCamera = true
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        isFrontCamera = false
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val bonePairs = listOf(
                PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
                PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
                PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
                PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
                PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
                PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
                PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
                PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP
            )
            bonePairs.forEach { (startId, endId) ->
                val start = skeletonPoints[startId]
                val end = skeletonPoints[endId]
                if (start != null && end != null) {
                    drawLine(
                        color = Color(0xFF00F5D4).copy(alpha = 0.75f),
                        start = Offset(start.x * size.width, start.y * size.height),
                        end = Offset(end.x * size.width, end.y * size.height),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            if (timeLeft > 0) {
                val targetCenter = Offset(
                    x = targetNorm.x * size.width,
                    y = targetNorm.y * size.height
                )
                drawCircle(
                    color = Color(0xFFFF2A85).copy(alpha = 0.35f),
                    radius = (58.dp.toPx() * pulseScale),
                    center = targetCenter,
                    style = Stroke(width = 4.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFBE0B), Color(0xFFFF2A85)),
                        center = targetCenter,
                        radius = 48.dp.toPx()
                    ),
                    radius = 48.dp.toPx(),
                    center = targetCenter
                )
                drawCircle(
                    color = Color.White,
                    radius = 16.dp.toPx(),
                    center = targetCenter
                )
            }

            detectedWrists.forEach { wrist ->
                val handPos = Offset(wrist.x * size.width, wrist.y * size.height)
                drawCircle(
                    color = Color(0xFF00F5D4).copy(alpha = 0.4f),
                    radius = 28.dp.toPx(),
                    center = handPos
                )
                drawCircle(
                    color = Color(0xFF00F5D4),
                    radius = 14.dp.toPx(),
                    center = handPos
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF0B0E1A).copy(alpha = 0.78f))
                .border(1.dp, Color(0xFF00F5D4).copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SCORE: $score",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (combo > 1 && timeLeft > 0) {
                            Surface(
                                color = Color(0xFFFFBE0B),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${combo}x",
                                    color = Color(0xFF0B0E1A),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Players: ${players.joinToString()}",
                        color = Color(0xFF00F5D4),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Text(
                    text = if (timeLeft > 0) formatTime(timeLeft) else "TIME UP!",
                    color = if (timeLeft <= 5) Color(0xFFFF2A85) else Color(0xFF00F5D4),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            val progress = (timeLeft.toFloat() / durationSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (timeLeft <= 5) Color(0xFFFF2A85) else Color(0xFF00F5D4),
                trackColor = Color.White.copy(alpha = 0.15f)
            )
        }

        if (timeLeft == 0) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF161B30).copy(alpha = 0.95f))
                    .border(2.dp, Color(0xFFFFBE0B), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🏆 MATCH COMPLETE!", color = Color(0xFFFFBE0B), fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text("$score PTS", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp)
                Text("Targets Smashed: $targetsSmashed", color = Color(0xFF00F5D4), fontWeight = FontWeight.SemiBold)
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (timeLeft == 0) {
                Button(
                    onClick = {
                        score = 0
                        combo = 1
                        targetsSmashed = 0
                        timeLeft = durationSeconds
                        roundId++
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00F5D4)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("🔄 Play Again", color = Color(0xFF0B0E1A), fontWeight = FontWeight.ExtraBold)
                }
            }
            OutlinedButton(
                onClick = onEndMatch,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF0B0E1A).copy(alpha = 0.8f))
            ) {
                Text("End Match", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processMlKitFrame(
    imageProxy: ImageProxy,
    poseDetector: PoseDetector,
    mirrorX: Boolean,
    onPoseDetected: (List<Offset>, Map<Int, Offset>) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }

    val rotation = imageProxy.imageInfo.rotationDegrees
    val inputImage = InputImage.fromMediaImage(mediaImage, rotation)

    val imgWidth = if (rotation == 90 || rotation == 270) imageProxy.height.toFloat() else imageProxy.width.toFloat()
    val imgHeight = if (rotation == 90 || rotation == 270) imageProxy.width.toFloat() else imageProxy.height.toFloat()

    poseDetector.process(inputImage)
        .addOnSuccessListener { pose ->
            val wrists = mutableListOf<Offset>()
            val landmarkMap = mutableMapOf<Int, Offset>()

            val trackedTypes = listOf(
                PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER,
                PoseLandmark.LEFT_ELBOW, PoseLandmark.RIGHT_ELBOW,
                PoseLandmark.LEFT_WRIST, PoseLandmark.RIGHT_WRIST,
                PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP
            )

            trackedTypes.forEach { type ->
                pose.getPoseLandmark(type)?.let { landmark ->
                    val rawX = (landmark.position.x / imgWidth).coerceIn(0f, 1f)
                    val normX = if (mirrorX) 1f - rawX else rawX
                    val normY = (landmark.position.y / imgHeight).coerceIn(0f, 1f)
                    val point = Offset(normX, normY)
                    landmarkMap[type] = point
                    if (type == PoseLandmark.LEFT_WRIST || type == PoseLandmark.RIGHT_WRIST) {
                        wrists.add(point)
                    }
                }
            }
            onPoseDetected(wrists, landmarkMap)
        }
        .addOnCompleteListener {
            imageProxy.close()
        }
}