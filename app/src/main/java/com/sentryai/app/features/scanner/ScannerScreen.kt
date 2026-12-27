package com.sentryai.app.features.scanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sentryai.app.core.ui.openAppSettings
import java.util.Locale

private fun hasCameraPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun ScannerRoute(viewModel: ScannerViewModel = hiltViewModel()) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
    var denied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        denied = !it
    }

    // The user may change the permission in system settings and come back.
    LifecycleResumeEffect(Unit) {
        granted = hasCameraPermission(context)
        onPauseOrDispose {}
    }

    if (granted) {
        CameraContent(viewModel)
    } else {
        PermissionContent(
            denied = denied,
            onRequest = { launcher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppSettings(context) },
        )
    }
}

@Composable
private fun PermissionContent(denied: Boolean, onRequest: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Camera access", style = MaterialTheme.typography.headlineSmall)
        Text(
            "SENTRY AI needs the camera to show the live view. Frames stay on this device " +
                "and are not saved. The camera runs only while this screen is open.",
        )
        Button(onClick = onRequest) { Text("Allow camera") }
        if (denied) {
            Text("Access was not granted. If no prompt appears, allow it in app settings.")
            OutlinedButton(onClick = onOpenSettings) { Text("Open app settings") }
        }
    }
}

@Composable
private fun CameraContent(viewModel: ScannerViewModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val previewView = remember {
        PreviewView(context).apply {
            // COMPATIBLE mode behaves correctly with screen transitions and overlays.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            // The whole image is shown, so boxes are never cropped away.
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }

    LaunchedEffect(owner, state.preferFront, state.attempt) {
        viewModel.startCamera(owner, previewView.surfaceProvider)
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopCamera() }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                if (state.paused) "Analysis paused" else "Analyzing: ${state.objects.size} detected",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (state.showStats && !state.paused) {
                val fps = state.fps?.let { String.format(Locale.US, "%.1f", it) } ?: "-"
                val time = state.inferenceMs?.toString() ?: "-"
                Text(
                    "$fps analyses per second, $time ms per detection",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            DetectionOverlay(
                objects = state.objects,
                zone = state.zone,
                imageWidth = state.imageWidth,
                imageHeight = state.imageHeight,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::retry) { Text("Retry") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = viewModel::togglePause, modifier = Modifier.weight(1f)) {
                    Text(if (state.paused) "Resume" else "Pause")
                }
                if (state.canSwitch) {
                    OutlinedButton(onClick = viewModel::switchCamera, modifier = Modifier.weight(1f)) {
                        Text("Switch camera")
                    }
                }
            }
        }
    }
}
