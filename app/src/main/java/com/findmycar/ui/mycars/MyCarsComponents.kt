package com.findmycar.ui.mycars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.findmycar.data.model.ParkedCar
import com.findmycar.ui.components.FullScreenPhotoDialog
import com.findmycar.ui.components.ParkedCarPhotoThumbnail
import com.findmycar.ui.vehicles.iconForVehicleType
import com.findmycar.utils.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ParkedCarCard(
    car: ParkedCar,
    onNavigateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentTimeMillis: Long = System.currentTimeMillis()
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
            ParkedCarHeader(car = car)

            Spacer(modifier = Modifier.height(12.dp))

            val formattedDate = DateTimeUtils.formatDateTime(car.timestamp)
            ParkedCarMetadataRow(
                icon = Icons.Default.AccessTime,
                text = formattedDate,
                accessibleDescription = "Aparcado el $formattedDate"
            )

            Spacer(modifier = Modifier.height(6.dp))

            val latFormatted = "%.5f".format(car.latitude)
            val lngFormatted = "%.5f".format(car.longitude)
            ParkedCarMetadataRow(
                icon = Icons.Default.LocationOn,
                text = "Lat: $latFormatted, Lng: $lngFormatted",
                accessibleDescription = "Ubicación GPS: latitud $latFormatted, longitud $lngFormatted"
            )

            if (car.hasPhoto()) {
                var showFullScreenPhoto by remember { mutableStateOf(false) }

                Spacer(modifier = Modifier.height(12.dp))
                ParkedCarPhotoThumbnail(
                    photoBase64 = car.photoBase64,
                    photoUri = car.photoUri,
                    contentDescription = "Foto de la plaza de aparcamiento para ${car.displayTitle()}, pulsa para ampliar",
                    onClick = { showFullScreenPhoto = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                )

                if (showFullScreenPhoto) {
                    FullScreenPhotoDialog(
                        photoBase64 = car.photoBase64,
                        photoUri = car.photoUri,
                        title = car.displayTitle(),
                        onDismiss = { showFullScreenPhoto = false }
                    )
                }
            }

            if (car.notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                ParkedCarNotesBox(notes = car.notes)
            }

            if (car.parkingMeterExpiryTimestamp != null) {
                Spacer(modifier = Modifier.height(12.dp))
                ParkingMeterStatusBanner(
                    expiryTimestamp = car.parkingMeterExpiryTimestamp,
                    currentTimeMillis = currentTimeMillis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            ParkedCarActionsRow(
                carName = car.carName,
                onNavigateClick = onNavigateClick,
                onDeleteClick = onDeleteClick,
                onShareClick = onShareClick,
                onCopyLinkClick = onCopyLinkClick
            )
        }
    }
}

@Composable
private fun ParkedCarHeader(car: ParkedCar) {
    val vehicleIcon = car.resolvedVehicleType()
        ?.let { iconForVehicleType(it) }
        ?: Icons.Default.DirectionsCar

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
                imageVector = vehicleIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = car.carName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (car.vehicleAlias.isNotBlank()) {
                    Text(
                        text = car.vehicleAlias,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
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
}

@Composable
private fun ParkedCarMetadataRow(
    icon: ImageVector,
    text: String,
    accessibleDescription: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = accessibleDescription
        }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ParkedCarNotesBox(notes: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Notas: $notes"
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
                text = notes,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ParkingMeterStatusBanner(
    expiryTimestamp: Long,
    currentTimeMillis: Long
) {
    val diffMillis = expiryTimestamp - currentTimeMillis
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val expiryTimeStr = timeFormat.format(Date(expiryTimestamp))

    val isExpired = diffMillis <= 0
    val containerColor = if (isExpired) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isExpired) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    val bannerText: String
    val accessibleText: String
    if (isExpired) {
        bannerText = "¡Ticket de parquímetro EXPIRADO! (Finalizó a las $expiryTimeStr)"
        accessibleText = "Aviso: El ticket de parquímetro expiró a las $expiryTimeStr"
    } else {
        val remainingMinutes = (diffMillis / (60 * 1000L)).toInt()
        val remainingHours = remainingMinutes / 60
        val minsLeft = remainingMinutes % 60
        val remainingText = when {
            remainingHours > 0 -> "${remainingHours}h ${minsLeft}m"
            remainingMinutes > 0 -> "$minsLeft min"
            else -> "< 1 min"
        }
        bannerText = "Ticket Zona Azul: Quedan $remainingText (Expira a las $expiryTimeStr)"
        accessibleText = "Ticket de parquímetro activo: quedan $remainingText, expira a las $expiryTimeStr"
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibleText
            }
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isExpired) Icons.Default.Warning else Icons.Default.Alarm,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = bannerText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isExpired) FontWeight.Bold else FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Composable
private fun ParkedCarActionsRow(
    carName: String,
    onNavigateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit
) {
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
                    contentDescription = "Cómo llegar al vehículo $carName"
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
                    contentDescription = "Liberar plaza del vehículo $carName"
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
                    contentDescription = "Compartir ubicación de $carName"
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
            text = "Sin vehículos aparcados",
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
