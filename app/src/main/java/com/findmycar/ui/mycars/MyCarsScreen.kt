package com.findmycar.ui.mycars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.findmycar.data.model.ParkedCar
import com.findmycar.ui.theme.FindMyCarTheme
import com.findmycar.utils.NavigationUtils
import com.findmycar.utils.ParkingAlarmScheduler
import com.findmycar.utils.ShareUtils
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun MyCarsScreen(
    viewModel: MyCarsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.userMessage) {
        val message = uiState.userMessage ?: return@LaunchedEffect
        val canUndo = uiState.lastDeletedCar != null
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (canUndo) "Deshacer" else null,
            duration = if (canUndo) SnackbarDuration.Long else SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed && canUndo) {
            viewModel.onUndoDeleteCar()
        } else {
            viewModel.onUserMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        MyCarsContent(
            uiState = uiState,
            onNavigateToCar = { car ->
                NavigationUtils.navigateToCoordinates(
                    context = context,
                    latitude = car.latitude,
                    longitude = car.longitude,
                    label = car.displayTitle()
                )
            },
            onDeleteCarClick = { car ->
                viewModel.onDeleteCarRequested(car)
            },
            onShareCar = { car ->
                ShareUtils.shareParkedCarLocation(
                    context = context,
                    carName = car.displayTitle(),
                    latitude = car.latitude,
                    longitude = car.longitude,
                    notes = car.notes
                )
            },
            onCopyLink = { car ->
                val copied = ShareUtils.copyLocationLinkToClipboard(
                    context = context,
                    carName = car.displayTitle(),
                    latitude = car.latitude,
                    longitude = car.longitude
                )
                viewModel.showMessage(
                    if (copied) "Se ha copiado el enlace al portapapeles"
                    else "No se pudo copiar el enlace al portapapeles"
                )
            },
            modifier = Modifier.padding(innerPadding)
        )
    }

    uiState.carToDelete?.let { car ->
        DeleteCarConfirmationDialog(
            carName = car.displayTitle(),
            onConfirm = {
                ParkingAlarmScheduler.cancelParkingAlarm(context, car.alarmRequestCode())
                viewModel.onConfirmDeleteCar()
            },
            onDismiss = { viewModel.onDismissDeleteDialog() }
        )
    }
}

@Composable
fun MyCarsContent(
    uiState: MyCarsUiState,
    onNavigateToCar: (ParkedCar) -> Unit,
    onDeleteCarClick: (ParkedCar) -> Unit,
    onShareCar: (ParkedCar) -> Unit,
    onCopyLink: (ParkedCar) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "Mis vehículos aparcados",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.isLoading) {
            Text("Actualizando el estado de tus vehículos...")
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.semantics {
                            contentDescription = "Cargando vehículos aparcados"
                        }
                    )
                }
            }

            uiState.parkedCars.isEmpty() -> {
                EmptyParkedCarsView(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                )
            }

            else -> {
                val hasParkingMeters = uiState.parkedCars.any { it.parkingMeterExpiryTimestamp != null }
                var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

                LaunchedEffect(hasParkingMeters, uiState.parkedCars) {
                    currentTimeMillis = System.currentTimeMillis()
                    if (!hasParkingMeters) return@LaunchedEffect
                    while (true) {
                        delay(15_000L.milliseconds)
                        currentTimeMillis = System.currentTimeMillis()
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = uiState.parkedCars,
                        key = { car -> car.id }
                    ) { car ->
                        ParkedCarCard(
                            car = car,
                            currentTimeMillis = currentTimeMillis,
                            onNavigateClick = { onNavigateToCar(car) },
                            onDeleteClick = { onDeleteCarClick(car) },
                            onShareClick = { onShareCar(car) },
                            onCopyLinkClick = { onCopyLink(car) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyCarsScreenEmptyPreview() {
    FindMyCarTheme {
        MyCarsContent(
            uiState = MyCarsUiState(isLoading = false, parkedCars = emptyList()),
            onNavigateToCar = {},
            onDeleteCarClick = {},
            onShareCar = {},
            onCopyLink = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MyCarsScreenWithDataPreview() {
    FindMyCarTheme {
        val sampleCars = listOf(
            ParkedCar(
                id = "1",
                carName = "Mi Seat Ibiza",
                latitude = 40.416775,
                longitude = -3.703790,
                photoUri = null,
                notes = "Plaza 34B cerca del ascensor azul en la planta -2",
                timestamp = System.currentTimeMillis() - 45 * 60 * 1000
            ),
            ParkedCar(
                id = "2",
                carName = "Vehículo de empresa",
                latitude = 40.418000,
                longitude = -3.705000,
                photoUri = null,
                notes = "Aparcado en zona verde",
                timestamp = System.currentTimeMillis() - 180 * 60 * 1000
            )
        )
        MyCarsContent(
            uiState = MyCarsUiState(isLoading = false, parkedCars = sampleCars),
            onNavigateToCar = {},
            onDeleteCarClick = {},
            onShareCar = {},
            onCopyLink = {}
        )
    }
}
