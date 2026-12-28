package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.model.SavedPcProfile
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repository managing cloud synchronization for saved target PC connection profiles.
 *
 * Persists and observes documents under `users/{userId}/pc_profiles`.
 *
 * @param context Application context used to resolve the Firestore database client.
 */
class PcProfilesRepository(private val context: Context) {

    private val firestore by lazy { FirestoreProvider.get(context) }

    /**
     * Emits a real-time reactive [Flow] of saved PC profiles for the specified [userId].
     *
     * @param userId Authenticated user UID.
     * @return Flow emitting updated profile lists upon remote database mutation.
     */
    internal fun observeProfiles(userId: String): Flow<CloudSnapshot<SavedPcProfile>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(CloudSnapshot.Error(true))
            close()
            return@callbackFlow
        }

        val ref = firestore.collection("users").document(userId).collection("pc_profiles")

        val listener: ListenerRegistration = ref.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                Log.w("PcProfilesRepo", "Listen failed", error)
                trySend(CloudSnapshot.Error(
                    error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        error.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
                ))
                close()
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val profiles = snapshot.documents.mapNotNull { doc ->
                    try {
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val ipAddress = doc.getString("ipAddress") ?: return@mapNotNull null
                        val port = doc.getLong("port")?.toInt() ?: 8889
                        val macAddress = doc.getString("macAddress") ?: ""
                        val isDefault = doc.getBoolean("isDefault") ?: false
                        val pointerSensitivity = doc.getDouble("pointerSensitivity") ?: 1.25
                        val accelerationMultiplier = doc.getDouble("accelerationMultiplier") ?: 1.20
                        val accelerationProfile = doc.getString("accelerationProfile") ?: "DYNAMIC"

                        SavedPcProfile(
                            id = doc.id,
                            name = name,
                            ipAddress = ipAddress,
                            port = port,
                            macAddress = macAddress,
                            isDefault = isDefault,
                            pointerSensitivity = pointerSensitivity,
                            accelerationMultiplier = accelerationMultiplier,
                            accelerationProfile = accelerationProfile
                        )
                    } catch (e: Exception) {
                        Log.e("PcProfilesRepo", "Error parsing profile", e)
                        null
                    }
                }
                trySend(CloudSnapshot.Data(profiles, snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites()))
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Saves or updates a target PC connection profile in Firestore.
     *
     * @param userId Authenticated user UID.
     * @param profile [SavedPcProfile] instance to persist.
     * @return [Result] containing document ID upon successful commit.
     */
    suspend fun saveProfile(userId: String, profile: SavedPcProfile): Result<String> {
        return try {
            val profilesCol = firestore.collection("users").document(userId).collection("pc_profiles")
            val docRef = if (profile.id.isNotBlank()) {
                profilesCol.document(profile.id)
            } else {
                profilesCol.document()
            }
            docRef.set(profile.toMap()).await()
            Result.success(docRef.id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e("PcProfilesRepo", "Failed to save profile", e)
            Result.failure(e)
        }
    }

    /**
     * Deletes a saved PC profile from the user's Firestore collection.
     *
     * @param userId Authenticated user UID.
     * @param profileId Unique document ID of the profile.
     */
    suspend fun deleteProfile(userId: String, profileId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(userId)
                .collection("pc_profiles").document(profileId)
                .delete().await()
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Log.e("PcProfilesRepo", "Failed to delete profile", e)
            Result.failure(e)
        }
    }
}
