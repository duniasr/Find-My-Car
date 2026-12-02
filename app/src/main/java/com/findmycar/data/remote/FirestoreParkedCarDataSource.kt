package com.findmycar.data.remote

import com.findmycar.data.model.ParkedCar
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirestoreParkedCarDataSource(
    private val userId: String,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ParkedCarDataSource {

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val PARKED_CARS_SUBCOLLECTION = "parked_cars"
    }

    private fun userSpotsCollection() = firestore
        .collection(USERS_COLLECTION)
        .document(userId)
        .collection(PARKED_CARS_SUBCOLLECTION)

    override suspend fun insertParkedCar(parkedCar: ParkedCar): String {
        val collection = userSpotsCollection()
        val docRef = if (parkedCar.id.isBlank()) {
            collection.document()
        } else {
            collection.document(parkedCar.id)
        }
        val spotWithId = parkedCar.copy(id = docRef.id)
        docRef.set(spotWithId).await()
        return docRef.id
    }

    override fun getAllParkedCars(): Flow<List<ParkedCar>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val registration = userSpotsCollection()
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val spots = snapshot?.documents?.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(ParkedCar::class.java)?.copy(id = doc.id)
                    }.getOrNull()
                } ?: emptyList()
                trySend(spots.toList())
            }

        awaitClose { registration.remove() }
    }

    override suspend fun deleteParkedCar(id: String) {
        if (id.isBlank()) return
        userSpotsCollection()
            .document(id)
            .delete()
            .await()
    }
}
