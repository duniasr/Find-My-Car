package com.findmycar.ui.mycars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.findmycar.data.local.ParkedCarEntity
import com.findmycar.ui.components.StatusCardComponent
import com.findmycar.ui.theme.FindMyCarTheme
import com.findmycar.utils.DateTimeUtils
import com.findmycar.utils.NavigationUtils
import com.findmycar.utils.ParkingAlarmScheduler
import com.findmycar.utils.ShareUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla principal de la Funcionalidad 3: Estado de vehículos aparcados y regreso.
 * Sigue el patrón MVVM + Clean Architecture y Jetpack Compose Material 3.
 */
@Composable
fun MyCarsScreen(
    viewModel: MyCarsViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Retroalimentación informativa accesible con opción de "Deshacer" (Reglas 3 y 6 de Shneiderman)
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
                    label = car.carName
                )
            },
            onDeleteCarClick = { car ->
                viewModel.onDeleteCarRequested(car)
            },
            onShareCar = { car ->
                ShareUtils.shareParkedCarLocation(
                    context = context,
                    carName = car.carName,
                    latitude = car.latitude,
                    longitude = car.longitude,
                    notes = car.notes
                )
            },
            onCopyLink = { car ->
                val copied = ShareUtils.copyLocationLinkToClipboard(
                    context = context,
                    carName = car.carName,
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

    // Diálogo de confirmación para liberar la plaza
    uiState.carToDelete?.let { car ->
        DeleteCarConfirmationDialog(
            carName = car.carName,
            onConfirm = {
                ParkingAlarmScheduler.cancelParkingAlarm(context, car.id)
                viewModel.onConfirmDeleteCar()
            },
            onDismiss = { viewModel.onDismissDeleteDialog() }
        )
    }
}

/**
 * Contenido desacoplado del estado para facilitar tests y Compose Previews.
 */
@Composable
fun MyCarsContent(
    uiState: MyCarsUiState,
    onNavigateToCar: (ParkedCarEntity) -> Unit,
    onDeleteCarClick: (ParkedCarEntity) -> Unit,
    onShareCar: (ParkedCarEntity) -> Unit,
    onCopyLink: (ParkedCarEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Encabezado de la pantalla
        Text(
            text = "Mis coches aparcados",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Componente de estado informativo
        val statusMessage = when {
            uiState.isLoading -> "Actualizando el estado de tus vehículos..."
            uiState.parkedCars.isEmpty() -> "No tienes ningún vehículo aparcado actualmente."
            uiState.parkedCars.size == 1 -> "Tienes 1 vehículo aparcado. Puedes consultar su ubicación y navegar hacia él."
            else -> "Tienes ${uiState.parkedCars.size} vehículos aparcados actualmente."
        }
        StatusCardComponent(message = statusMessage)

        Spacer(modifier = Modifier.height(16.dp))

        // Cuerpo condicional según el estado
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

/**
 * Tarjeta individual que muestra el estado y detalles de un coche aparcado.
 */
@Composable
fun ParkedCarCard(
    car: ParkedCarEntity,
    onNavigateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Fila superior: Nombre del coche y chip de estado relativo
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = car.carName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = DateTimeUtils.getRelativeTimeSpan(car.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Información de fecha y hora exacta
            val formattedDate = DateTimeUtils.formatDateTime(car.timestamp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Aparcado el $formattedDate"
                }
            ) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Información de coordenadas GPS
            val latFormatted = "%.5f".format(car.latitude)
            val lngFormatted = "%.5f".format(car.longitude)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Ubicación GPS: latitud $latFormatted, longitud $lngFormatted"
                }
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Lat: $latFormatted, Lng: $lngFormatted",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Imagen de la plaza de aparcamiento si está disponible
            if (!car.photoUri.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                AsyncImage(
                    model = car.photoUri,
                    contentDescription = "Foto de la plaza de aparcamiento para ${car.carName}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            // Notas o referencias adicionales si existen
            if (car.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {
                            contentDescription = "Notas: ${car.notes}"
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(16.dp)
                                .padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = car.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Estado del ticket de parquímetro / Zona azul
            if (car.parkingMeterExpiryTimestamp != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val now = System.currentTimeMillis()
                val diffMillis = car.parkingMeterExpiryTimestamp - now
                val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
                val expiryTimeStr = timeFormat.format(Date(car.parkingMeterExpiryTimestamp))

                if (diffMillis <= 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Aviso: El ticket de parquímetro expiró a las $expiryTimeStr"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "¡Ticket de parquímetro EXPIRADO! (Finalizó a las $expiryTimeStr)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                } else {
                    val remainingMinutes = (diffMillis / (60 * 1000L)).toInt()
                    val remainingHours = remainingMinutes / 60
                    val minsLeft = remainingMinutes % 60
                    val remainingText = if (remainingHours > 0) {
                        "${remainingHours}h ${minsLeft}m"
                    } else {
                        "$minsLeft min"
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Ticket de parquímetro activo: quedan $remainingText, expira a las $expiryTimeStr"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ticket Zona Azul: Quedan $remainingText (Expira a las $expiryTimeStr)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            // Botones de acción: Navegar de regreso y Liberar plaza
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onNavigateClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Cómo llegar al coche ${car.carName}"
                        },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Cómo llegar")
                }

                OutlinedButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Liberar plaza del coche ${car.carName}"
                        },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = "Liberar")
                }

                Box {
                    var showShareMenu by remember { mutableStateOf(false) }

                    FilledTonalIconButton(
                        onClick = { showShareMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir ubicación de ${car.carName}"
                        )
                    }

                    DropdownMenu(
                        expanded = showShareMenu,
                        onDismissRequest = { showShareMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Copiar enlace") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showShareMenu = false
                                onCopyLinkClick()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Enviar a otra app") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showShareMenu = false
                                onShareClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vista mostrada cuando no hay coches registrados actualmente en la base de datos.
 */
@Composable
fun EmptyParkedCarsView(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.DirectionsCar,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            modifier = Modifier.size(80.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Sin coches aparcados",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Cuando registres la ubicación de tu vehículo desde la pestaña de aparcamiento, aparecerá aquí junto con la ruta de regreso.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Diálogo de confirmación para liberar la plaza del vehículo.
 */
@Composable
fun DeleteCarConfirmationDialog(
    carName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Liberar plaza")
        },
        text = {
            Text(text = "¿Estás seguro de que deseas marcar \"$carName\" como retirado y liberar la plaza?")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "Liberar", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancelar")
            }
        }
    )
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
            ParkedCarEntity(
                id = 1,
                carName = "Mi Seat Ibiza",
                latitude = 40.416775,
                longitude = -3.703790,
                photoUri = null,
                notes = "Plaza 34B cerca del ascensor azul en la planta -2",
                timestamp = System.currentTimeMillis() - 45 * 60 * 1000
            ),
            ParkedCarEntity(
                id = 2,
                carName = "Coche de empresa",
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
