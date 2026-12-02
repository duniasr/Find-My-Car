package com.findmycar.data.remote

import com.findmycar.data.model.Vehicle
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreVehicleDataSource(
    private val userId: String,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : VehicleDataSource {

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val VEHICLES_SUBCOLLECTION = "vehicles"
    }

    private fun userVehiclesCollection() = firestore
        .collection(USERS_COLLECTION)
        .document(userId)
        .collection(VEHICLES_SUBCOLLECTION)

    override fun getAllVehicles(): Flow<List<Vehicle>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val registration = userVehiclesCollection()
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val vehicles = snapshot?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(Vehicle::class.java)?.copy(id = doc.id)
                    }.getOrNull()
                } ?: emptyList()
                trySend(vehicles.toList())
            }

        awaitClose { registration.remove() }
    }

    override suspend fun saveVehicle(vehicle: Vehicle): String {
        val collection = userVehiclesCollection()
        val docRef = if (vehicle.id.isBlank()) {
            collection.document()
        } else {
            collection.document(vehicle.id)
        }
        val vehicleWithId = vehicle.copy(id = docRef.id)
        docRef.set(vehicleWithId).await()
        return docRef.id
    }

    override suspend fun deleteVehicle(id: String) {
        if (id.isBlank()) return
        userVehiclesCollection()
            .document(id)
            .delete()
            .await()
    }
}
