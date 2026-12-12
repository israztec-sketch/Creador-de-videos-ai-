package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.SceneItem
import com.example.model.VideoProject
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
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

class ProjectRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Debes iniciar sesión con Google antes de acceder a tus proyectos.")
    }

    fun observeProjects(userId: String): Flow<List<VideoProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "El usuario autenticado no coincide." }
        val path = "users/$uid/projects"
        emitAll(
            db.collection("users").document(uid).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc -> parseProject(doc) }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun createProject(project: VideoProject): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("projects")
            val docRef = if (project.id.isNotBlank() && project.id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                colRef.document(project.id)
            } else {
                colRef.document()
            }
            docPath = docRef.path

            val safeTitle = project.title.trim().ifBlank { "Video sin título" }.take(140)
            val safeScript = project.script.trim().ifBlank { safeTitle }.take(10000)
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", safeTitle)
                put("script", safeScript)
                put("aspectRatio", project.parsedAspectRatio.name)
                put("visualStyle", project.visualStyle.trim().ifBlank { "Cinematográfico" }.take(40))
                put("avatarId", project.avatarId.trim().ifBlank { "avatar_sofia" }.take(64))
                put("avatarLayout", project.parsedAvatarLayout.name)
                put("voiceName", project.voiceName.trim().ifBlank { "Kore" }.take(40))
                put("voiceEngine", project.parsedVoiceEngine.name)
                put("voiceEmotion", project.voiceEmotion.trim().ifBlank { "Entusiasta" }.take(40))
                put("voiceSpeed", project.voiceSpeed.coerceIn(0.5, 2.0))
                put("voicePitch", project.voicePitch.coerceIn(0.5, 2.0))
                if (project.youtubeDescription.isNotBlank()) {
                    put("youtubeDescription", project.youtubeDescription.take(2000))
                }
                if (project.youtubeTags.isNotEmpty()) {
                    put("youtubeTags", project.youtubeTags.take(15).map { it.take(50) })
                }
                put("scenes", project.scenes.take(20).map { it.toFirestoreMap() })
                put("status", project.parsedStatus.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProject(project: VideoProject): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.id.isNotBlank()) { "El ID del proyecto es obligatorio para actualizar." }
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(project.id)
            docPath = docRef.path

            val safeTitle = project.title.trim().ifBlank { "Video sin título" }.take(140)
            val safeScript = project.script.trim().ifBlank { safeTitle }.take(10000)
            val updateMap = buildMap<String, Any> {
                put("title", safeTitle)
                put("script", safeScript)
                put("aspectRatio", project.parsedAspectRatio.name)
                put("visualStyle", project.visualStyle.trim().ifBlank { "Cinematográfico" }.take(40))
                put("avatarId", project.avatarId.trim().ifBlank { "avatar_sofia" }.take(64))
                put("avatarLayout", project.parsedAvatarLayout.name)
                put("voiceName", project.voiceName.trim().ifBlank { "Kore" }.take(40))
                put("voiceEngine", project.parsedVoiceEngine.name)
                put("voiceEmotion", project.voiceEmotion.trim().ifBlank { "Entusiasta" }.take(40))
                put("voiceSpeed", project.voiceSpeed.coerceIn(0.5, 2.0))
                put("voicePitch", project.voicePitch.coerceIn(0.5, 2.0))
                put("youtubeDescription", project.youtubeDescription.take(2000))
                put("youtubeTags", project.youtubeTags.take(15).map { it.take(50) })
                put("scenes", project.scenes.take(20).map { it.toFirestoreMap() })
                put("status", project.parsedStatus.name)
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            require(projectId.isNotBlank()) { "El ID del proyecto no puede estar vacío." }
            val docRef = db.collection("users").document(uid)
                .collection("projects").document(projectId)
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

    private fun parseProject(doc: DocumentSnapshot): VideoProject? {
        val data = doc.data ?: return null
        val rawScenes = (data["scenes"] as? List<*>)
            ?.mapNotNull { (it as? Map<*, *>)?.let(SceneItem::fromMap) }
            ?: emptyList()
        val rawTags = (data["youtubeTags"] as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        return VideoProject(
            id = doc.id,
            userId = (data["userId"] as? String).orEmpty(),
            title = (data["title"] as? String).orEmpty(),
            script = (data["script"] as? String).orEmpty(),
            aspectRatio = (data["aspectRatio"] as? String).orEmpty(),
            visualStyle = (data["visualStyle"] as? String).orEmpty(),
            avatarId = (data["avatarId"] as? String).orEmpty(),
            avatarLayout = (data["avatarLayout"] as? String).orEmpty(),
            voiceName = (data["voiceName"] as? String).orEmpty(),
            voiceEngine = (data["voiceEngine"] as? String).orEmpty(),
            voiceEmotion = (data["voiceEmotion"] as? String).orEmpty(),
            voiceSpeed = (data["voiceSpeed"] as? Number)?.toDouble() ?: 1.0,
            voicePitch = (data["voicePitch"] as? Number)?.toDouble() ?: 1.0,
            youtubeDescription = (data["youtubeDescription"] as? String).orEmpty(),
            youtubeTags = rawTags,
            scenes = rawScenes,
            status = (data["status"] as? String).orEmpty(),
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }
}
