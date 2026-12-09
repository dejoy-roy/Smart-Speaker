package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.StoredAudioPreferences
import com.example.model.DeviceAudioProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SpeakerCloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user Firestore operation.")
        }
        return uid
    }

    fun observeUserSettings(userId: String): Flow<CloudUserSettings?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        CloudUserSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDeviceProfiles(userId: String): Flow<List<DeviceAudioProfile>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/device_profiles"
        emitAll(
            db.collection("users").document(uid).collection("device_profiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudDeviceProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { it.toDomainProfile() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserSettings(
        userId: String,
        displayName: String?,
        prefs: StoredAudioPreferences
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    SpeakerCloudMapper.toUserSettingsUpdatePayload(displayName, prefs)
                ).await()
            } else {
                docRef.set(
                    SpeakerCloudMapper.toUserSettingsCreatePayload(uid, displayName, prefs)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertDeviceProfile(
        userId: String,
        profile: DeviceAudioProfile
    ): Result<Unit> {
        val safeDocId = SpeakerCloudMapper.toFirestoreProfileDocId(profile.deviceId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/device_profiles/$safeDocId"
        return try {
            val uid = requireUserId(userId)
            require(profile.deviceId.isNotBlank()) { "Device ID must not be blank" }
            require(profile.deviceName.isNotBlank()) { "Device name must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("device_profiles").document(safeDocId)
            docPath = docRef.path

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    SpeakerCloudMapper.toDeviceProfileUpdatePayload(profile)
                ).await()
            } else {
                docRef.set(
                    SpeakerCloudMapper.toDeviceProfileCreatePayload(uid, profile)
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDeviceProfile(
        userId: String,
        deviceId: String
    ): Result<Unit> {
        val safeDocId = SpeakerCloudMapper.toFirestoreProfileDocId(deviceId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/device_profiles/$safeDocId"
        return try {
            val uid = requireUserId(userId)
            require(deviceId.isNotBlank()) { "Device ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("device_profiles").document(safeDocId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
