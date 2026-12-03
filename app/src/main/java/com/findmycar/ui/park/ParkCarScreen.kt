package com.findmycar.ui.park

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.findmycar.ui.components.FullScreenPhotoDialog
import com.findmycar.utils.ImageUtils
import com.findmycar.utils.LocationUtils
import com.findmycar.utils.ParkingAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ParkCarScreen(
    viewModel: ParkCarViewModel,
    modifier: Modifier = Modifier,
    onManageVehiclesClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showFullScreenPhoto by remember { mutableStateOf(false) }

    val processSelectedPhoto: (Uri, Boolean) -> Unit = { uri, deleteTempAfterEncode ->
        viewModel.setProcessingPhoto(true)
        coroutineScope.launch {
            val encoded = withContext(Dispatchers.IO) {
                ImageUtils.encodeUriToBase64(context, uri).also { result ->
                    if (result != null && deleteTempAfterEncode) {
                        ImageUtils.deleteAppTempImage(context, uri)
                    }
                }
            }
            if (encoded != null) {
                viewModel.updatePhoto(uri = null, base64 = encoded)
            } else {
                viewModel.setProcessingPhoto(false)
                viewModel.showMessage("No se pudo procesar la foto seleccionada")
            }
        }
    }

    val fetchLocation: () -> Unit = {
        viewModel.setFetchingLocation(true)
        LocationUtils.getCurrentLocation(
            context = context,
            onLocationReceived = { location ->
                viewModel.updateLocation(location.latitude, location.longitude)
            },
            onError = {
                viewModel.setFetchingLocation(false)
                viewModel.showMessage("No se pudo obtener la ubicación")
            }
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = tempPhotoUri
        if (success && capturedUri != null) {
            processSelectedPhoto(capturedUri, true)
        } else if (capturedUri != null) {
            ImageUtils.deleteAppTempImage(context, capturedUri)
        }
        tempPhotoUri = null
    }

    val launchCamera: () -> Unit = {
        val uri = ImageUtils.createTempImageUri(context)
        tempPhotoUri = uri
        cameraLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchCamera()
        } else {
            viewModel.showMessage("Se requiere permiso de cámara para hacer una foto")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineLocationGranted || coarseLocationGranted) {
            fetchLocation()
        } else {
            viewModel.showMessage("Se requieren permisos de ubicación")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            viewModel.showMessage("Se requieren permisos de notificación para recibir el aviso del parquímetro")
        }
    }

    LaunchedEffect(uiState.userMessage) {
        val message = uiState.userMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short
        )
        viewModel.onUserMessageShown()
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Registrar aparcamiento",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )

            VehicleSelectionCard(
                uiState = uiState,
                onSelectSavedVehicle = viewModel::selectSavedVehicle,
                onSelectOtherVehicle = viewModel::selectOtherVehicle,
                onManualPlateChange = viewModel::updateCarName,
                onManageVehiclesClick = onManageVehiclesClick
            )

            LocationSectionCard(
                latitude = uiState.latitude,
                longitude = uiState.longitude,
                isFetchingLocation = uiState.isFetchingLocation,
                onFetchLocationClick = {
                    val hasFineLocation = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    val hasCoarseLocation = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasFineLocation || hasCoarseLocation) {
                        fetchLocation()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            )

            PhotoSectionCard(
                photoBase64 = uiState.photoBase64,
                photoUri = uiState.photoUri,
                isProcessingPhoto = uiState.isProcessingPhoto,
                onTakePhotoClick = {
                    val hasCameraPermission = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED

                    if (hasCameraPermission) {
                        launchCamera()
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onClearPhotoClick = viewModel::clearPhoto,
                onPreviewPhotoClick = { showFullScreenPhoto = true }
            )

            NotesSectionCard(
                notes = uiState.notes,
                onNotesChange = viewModel::updateNotes
            )

            ParkingMeterSectionCard(
                hasParkingMeter = uiState.hasParkingMeter,
                parkingDurationMinutes = uiState.parkingDurationMinutes,
                advanceNoticeMinutes = uiState.advanceNoticeMinutes,
                onToggleParkingMeter = { isChecked ->
                    viewModel.updateHasParkingMeter(isChecked)
                    if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val hasNotifPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!hasNotifPermission) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                },
                onDurationChange = viewModel::updateParkingDurationMinutes,
                onAdvanceNoticeChange = viewModel::updateAdvanceNoticeMinutes
            )

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    viewModel.saveParkedCar { spotId, carName, expiryTimestamp, advanceMinutes ->
                        if (expiryTimestamp != null) {
                            ParkingAlarmScheduler.scheduleParkingAlarm(
                                context = context,
                                carId = spotId.hashCode(),
                                carName = carName,
                                expiryTimestamp = expiryTimestamp,
                                advanceMinutes = advanceMinutes
                            )
                        }
                    }
                },
                enabled = uiState.isLicensePlateValid && uiState.latitude != null && uiState.longitude != null && !uiState.isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        text = "Guardar aparcamiento",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showFullScreenPhoto) {
        FullScreenPhotoDialog(
            photoBase64 = uiState.photoBase64,
            photoUri = uiState.photoUri,
            title = uiState.carName.ifBlank { "Foto de la plaza" },
            onDismiss = { showFullScreenPhoto = false }
        )
    }
}
