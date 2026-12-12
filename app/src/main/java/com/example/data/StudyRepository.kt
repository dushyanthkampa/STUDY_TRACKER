package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.GeneratedFlashcardDraft
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<UserStudyProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserStudyProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeTasks(userId: String): Flow<List<StudyTask>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeTimetableSlots(userId: String): Flow<List<TimetableSlot>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/timetableSlots"
        emitAll(
            userDoc(uid).collection("timetableSlots")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimetableSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observePhases(userId: String): Flow<List<RoadmapPhase>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/phases"
        emitAll(
            userDoc(uid).collection("phases")
                .orderBy("phaseNumber", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoadmapPhase::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeRoadmapItems(userId: String): Flow<List<RoadmapChecklistItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/roadmapItems"
        emitAll(
            userDoc(uid).collection("roadmapItems")
                .orderBy("orderIndex", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RoadmapChecklistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeProjects(userId: String): Flow<List<StudyProject>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/projects"
        emitAll(
            userDoc(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeAssessments(userId: String): Flow<List<StudyAssessment>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/assessments"
        emitAll(
            userDoc(uid).collection("assessments")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyAssessment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeActivities(userId: String): Flow<List<ActivityLog>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/activities"
        emitAll(
            userDoc(uid).collection("activities")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivityLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<StudyNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/notifications"
        emitAll(
            userDoc(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeFlashcards(userId: String): Flow<List<StudyFlashcard>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/flashcards"
        emitAll(
            userDoc(uid).collection("flashcards")
                .orderBy("dueAtMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyFlashcard::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun ensureInitialDataSeeded(userId: String, googleDisplayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val profileSnap = userDoc(uid).get().await()
            if (profileSnap.exists() && profileSnap.getBoolean("seeded") == true) {
                ensureRoadmapChecklistSeeded(uid)
                ensureFlashcardsSeeded(uid)
                return Result.success(Unit)
            }

            val cleanName = googleDisplayName?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(80)
                ?: "Aarav Kulkarni"

            val batch = db.batch()
            val now = FieldValue.serverTimestamp()
            val seedChecklist = buildSeedRoadmapChecklist()
            val totalRoadmapTopics = seedChecklist.size.toLong()
            val completedRoadmapTopics = seedChecklist.count { it.completed }.toLong()

            batch.set(
                userDoc(uid),
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "roleSubtitle" to "3rd Yr CSE (AI/ML)",
                    "currentDay" to 3L,
                    "totalDays" to 121L,
                    "focusedHoursTotal" to 11.5,
                    "dailyTargetHours" to 4.0,
                    "weeklyTargetHours" to 28.0,
                    "streakDays" to 3L,
                    "xpEarned" to 420L,
                    "topicsCompleted" to completedRoadmapTopics,
                    "totalTopics" to totalRoadmapTopics,
                    "queuedForRevision" to 3L,
                    "codingSolved" to 14L,
                    "avgMockScore" to 86L,
                    "quizzesTaken" to 2L,
                    "seeded" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )

            val tasksRef = userDoc(uid).collection("tasks")
            val seedTasks = listOf(
                Triple("task_1", "Python OOP class hierarchy notes", Triple(60L, "Phase 1", true)),
                Triple("task_2", "Solve 3 inheritance & polymorphism exercises", Triple(60L, "High", false)),
                Triple("task_3", "Build StudentManager JSON persistence module", Triple(60L, "Project", false)),
                Triple("task_4", "Review exception handling flashcards (15 cards)", Triple(45L, "Revision", false)),
            )
            seedTasks.forEach { (id, title, meta) ->
                val (mins, tag, done) = meta
                batch.set(
                    tasksRef.document(id),
                    mapOf(
                        "title" to title,
                        "durationMinutes" to mins,
                        "durationLabel" to "${mins}m",
                        "tag" to tag,
                        "completed" to done,
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            }

            val slotsRef = userDoc(uid).collection("timetableSlots")
            val seedSlots = listOf(
                listOf("slot_1", "7:00 – 8:00 PM", "Concept learning: OOP, Classes & Objects", "Completed", 0L),
                listOf("slot_2", "8:00 – 9:00 PM", "Guided practice: Inheritance & Polymorphism", "In Progress", 1L),
                listOf("slot_3", "9:00 – 9:15 PM", "Scheduled Break (15 min)", "Break", 2L),
                listOf("slot_4", "9:15 – 10:15 PM", "Independent coding: CLI Student Manager", "Upcoming", 3L),
                listOf("slot_5", "10:15 – 11:00 PM", "Revision, quiz & daily progress log", "Upcoming", 4L),
            )
            seedSlots.forEach { s ->
                batch.set(
                    slotsRef.document(s[0] as String),
                    mapOf(
                        "timeRange" to s[1],
                        "activity" to s[2],
                        "status" to s[3],
                        "orderIndex" to s[4],
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            }

            val phasesRef = userDoc(uid).collection("phases")
            val seedPhases = listOf(
                listOf("phase_01", 1L, "Python + Fundamentals", "OOP, decorators, pathlib, pytest, JSON"),
                listOf("phase_02", 2L, "DSA + Problem Solving", "Arrays, hash maps, trees, graphs, DP"),
                listOf("phase_03", 3L, "SQL + Databases", "Joins, window functions, indexing, CTEs"),
                listOf("phase_04", 4L, "Math & Stats", "Linear algebra, calculus, probability, Bayes"),
                listOf("phase_05", 5L, "Machine Learning", "Regression, trees, ensembles, scikit-learn"),
                listOf("phase_06", 6L, "Deep Learning", "PyTorch, backprop, CNNs, attention, transformers"),
                listOf("phase_07", 7L, "GenAI & LLMs", "Prompting, RAG, embeddings, agents, evals"),
                listOf("phase_08", 8L, "MLOps & Deployment", "FastAPI, Docker, tracking, model serving"),
                listOf("phase_09", 9L, "Capstone Projects", "End-to-end portfolio repositories"),
                listOf("phase_10", 10L, "Internships & Interview Prep", "Resume, ML system design, mock interviews"),
            )
            seedPhases.forEach { p ->
                val phaseNum = p[1] as Long
                val phaseItems = seedChecklist.filter { it.phaseNumber == phaseNum }
                batch.set(
                    phasesRef.document(p[0] as String),
                    mapOf(
                        "phaseNumber" to phaseNum,
                        "title" to p[2],
                        "completedTopics" to phaseItems.count { it.completed }.toLong(),
                        "totalTopics" to phaseItems.size.toLong().coerceAtLeast(1L),
                        "notes" to p[3],
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            }

            val roadmapItemsRef = userDoc(uid).collection("roadmapItems")
            seedChecklist.forEach { item ->
                batch.set(
                    roadmapItemsRef.document(item.id),
                    mapOf(
                        "phaseNumber" to item.phaseNumber,
                        "title" to item.title,
                        "completed" to item.completed,
                        "orderIndex" to item.orderIndex,
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            }

            val projectsRef = userDoc(uid).collection("projects")
            batch.set(
                projectsRef.document("proj_1"),
                mapOf(
                    "title" to "Student Management CLI",
                    "techStack" to "Python · OOP · JSON · Git",
                    "progressPercent" to 65L,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            batch.set(
                projectsRef.document("proj_2"),
                mapOf(
                    "title" to "Python File Organizer",
                    "techStack" to "Python · pathlib · pytest",
                    "progressPercent" to 15L,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )

            val assessRef = userDoc(uid).collection("assessments")
            batch.set(
                assessRef.document("assess_1"),
                mapOf(
                    "title" to "Phase 1 OOP Mock Test",
                    "scheduleLabel" to "Sun, Dec 13 · 10:15 PM",
                    "badgeLabel" to "Tomorrow",
                    "badgeTone" to "error",
                    "scorePercent" to 0L,
                    "completed" to false,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            batch.set(
                assessRef.document("assess_2"),
                mapOf(
                    "title" to "DSA Diagnostic Quiz",
                    "scheduleLabel" to "Fri, Dec 18 · 9:15 PM",
                    "badgeLabel" to "6 days",
                    "badgeTone" to "secondary",
                    "scorePercent" to 0L,
                    "completed" to false,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            batch.set(
                assessRef.document("assess_3"),
                mapOf(
                    "title" to "College DBMS Assignment",
                    "scheduleLabel" to "Mon, Dec 21 · 5:00 PM",
                    "badgeLabel" to "College",
                    "badgeTone" to "warning",
                    "scorePercent" to 0L,
                    "completed" to false,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )

            val actRef = userDoc(uid).collection("activities")
            batch.set(
                actRef.document("act_1"),
                mapOf(
                    "description" to "Passed \"BankAccount Class\" test suite (6/6)",
                    "timeLabel" to "Today · 7:55 PM",
                    "iconType" to "check",
                    "hoursLogged" to 0.0,
                    "createdAt" to now,
                ),
            )
            batch.set(
                actRef.document("act_2"),
                mapOf(
                    "description" to "Logged 4.0h Focus Session (Day 2)",
                    "timeLabel" to "Dec 11 · 11:00 PM",
                    "iconType" to "timer",
                    "hoursLogged" to 4.0,
                    "createdAt" to now,
                ),
            )
            batch.set(
                actRef.document("act_3"),
                mapOf(
                    "description" to "Queued \"Decorators & Closures\" for revision",
                    "timeLabel" to "Dec 11 · 10:30 PM",
                    "iconType" to "revision",
                    "hoursLogged" to 0.0,
                    "createdAt" to now,
                ),
            )

            val notifRef = userDoc(uid).collection("notifications")
            batch.set(
                notifRef.document("notif_1"),
                mapOf(
                    "title" to "Evening Block Active",
                    "body" to "7:00 – 11:00 PM study session is underway. Next: Inheritance & Polymorphism.",
                    "timeLabel" to "7:00 PM",
                    "read" to false,
                    "createdAt" to now,
                ),
            )
            batch.set(
                notifRef.document("notif_2"),
                mapOf(
                    "title" to "Phase 1 OOP Mock Test Tomorrow",
                    "body" to "Scheduled for Sun, Dec 13 at 10:15 PM. Complete 15 revision flashcards first.",
                    "timeLabel" to "6:15 PM",
                    "read" to false,
                    "createdAt" to now,
                ),
            )
            batch.set(
                notifRef.document("notif_3"),
                mapOf(
                    "title" to "3 Topics Queued for Revision",
                    "body" to "Decorators, Closures, and Exception Hierarchy are due for spaced repetition.",
                    "timeLabel" to "Yesterday",
                    "read" to false,
                    "createdAt" to now,
                ),
            )

            val nowMillis = System.currentTimeMillis()
            val flashcardsRef = userDoc(uid).collection("flashcards")
            buildSeedFlashcards().forEachIndexed { idx, spec ->
                batch.set(
                    flashcardsRef.document(spec.id),
                    mapOf(
                        "question" to spec.question,
                        "answer" to spec.answer,
                        "codeSnippet" to spec.codeSnippet,
                        "topicTag" to spec.topicTag,
                        "phaseNumber" to spec.phaseNumber,
                        "easeFactor" to 2.5,
                        "intervalDays" to 0L,
                        "repetitions" to 0L,
                        "lapses" to 0L,
                        "dueAtMillis" to (nowMillis - (6 - idx) * 60_000L).coerceAtLeast(0L),
                        "lastReviewedAtMillis" to 0L,
                        "createdAt" to now,
                        "updatedAt" to now,
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(
        userId: String,
        title: String,
        durationMinutes: Long,
        tag: String,
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanTag = tag.trim().ifEmpty { "Medium" }.take(30)
        val clampedMins = durationMinutes.coerceIn(5L, 480L)
        val path = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) {
                "Task title must be between 1 and 160 characters."
            }
            val docRef = userDoc(uid).collection("tasks").document()
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "durationMinutes" to clampedMins,
                    "durationLabel" to "${clampedMins}m",
                    "tag" to cleanTag,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        userId: String,
        taskId: String,
        completed: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(taskId.isNotBlank())
            userDoc(uid).collection("tasks").document(taskId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(taskId.isNotBlank())
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private data class SeedChecklistSpec(
        val id: String,
        val phaseNumber: Long,
        val title: String,
        val completed: Boolean,
        val orderIndex: Long,
    )

    private fun buildSeedRoadmapChecklist(): List<SeedChecklistSpec> {
        val raw = listOf(
            // Phase 1: Python + Fundamentals
            Triple(1L, "Classes, inheritance & OOP design patterns", true),
            Triple(1L, "Decorators, generators & closures", true),
            Triple(1L, "Virtual environments, pathlib & JSON I/O", true),
            Triple(1L, "Unit testing & fixtures with pytest", false),
            Triple(1L, "Asyncio & static type annotations", false),
            // Phase 2: DSA + Problem Solving
            Triple(2L, "Arrays, sliding window & two pointers", true),
            Triple(2L, "Hash maps, sets & frequency counters", false),
            Triple(2L, "Stacks, queues & monotonic structures", false),
            Triple(2L, "Binary trees, BST traversals & heaps", false),
            Triple(2L, "Graphs (BFS/DFS) & dynamic programming", false),
            // Phase 3: SQL + Databases
            Triple(3L, "SELECT filtering, aggregations & GROUP BY", false),
            Triple(3L, "INNER/LEFT JOINs & relational schema design", false),
            Triple(3L, "CTEs & subqueries for analytics", false),
            Triple(3L, "Window functions (ROW_NUMBER, RANK, LAG)", false),
            Triple(3L, "Indexing, EXPLAIN plans & query tuning", false),
            // Phase 4: Math & Stats
            Triple(4L, "Vectors, matrices, dot products & SVD", false),
            Triple(4L, "Eigenvalues, eigenvectors & projections", false),
            Triple(4L, "Partial derivatives, chain rule & gradients", false),
            Triple(4L, "Probability distributions & Bayes' theorem", false),
            Triple(4L, "Hypothesis testing & confidence intervals", false),
            // Phase 5: Machine Learning
            Triple(5L, "Linear & logistic regression from scratch", false),
            Triple(5L, "Feature engineering, scaling & pipelines", false),
            Triple(5L, "Decision trees, random forests & XGBoost", false),
            Triple(5L, "Cross-validation, ROC-AUC & F1 metrics", false),
            Triple(5L, "Clustering (K-Means, DBSCAN) & PCA", false),
            // Phase 6: Deep Learning
            Triple(6L, "Tensors, autograd & PyTorch training loops", false),
            Triple(6L, "MLPs, activations & dropout regularization", false),
            Triple(6L, "CNNs, convolutions & residual blocks", false),
            Triple(6L, "Sequence modeling & scaled dot-product attention", false),
            Triple(6L, "Transformer encoder/decoder architecture", false),
            // Phase 7: GenAI & LLMs
            Triple(7L, "Tokenization, context windows & sampling", false),
            Triple(7L, "Structured prompting & few-shot patterns", false),
            Triple(7L, "Embeddings, chunking & vector search (RAG)", false),
            Triple(7L, "Function calling, tool use & AI agents", false),
            Triple(7L, "LLM evaluation & LoRA fine-tuning", false),
            // Phase 8: MLOps & Deployment
            Triple(8L, "FastAPI inference endpoints & Pydantic schemas", false),
            Triple(8L, "Dockerfiles & reproducible ML containers", false),
            Triple(8L, "Experiment tracking & model registry", false),
            Triple(8L, "CI/CD model checks & automated tests", false),
            Triple(8L, "Latency monitoring & data drift alerts", false),
            // Phase 9: Capstone Projects
            Triple(9L, "End-to-end tabular ML prediction service", false),
            Triple(9L, "Domain-grounded RAG knowledge assistant", false),
            Triple(9L, "Computer vision classifier with FastAPI UI", false),
            Triple(9L, "Live telemetry dashboard & model benchmarks", false),
            Triple(9L, "Architecture docs, READMEs & live demos", false),
            // Phase 10: Internships & Interview Prep
            Triple(10L, "AI/ML resume bullets & portfolio audit", false),
            Triple(10L, "ML theory & probability rapid-fire drills", false),
            Triple(10L, "End-to-end ML system design case studies", false),
            Triple(10L, "Timed Python & SQL coding mock rounds", false),
            Triple(10L, "Behavioral stories & project deep-dives", false),
        )
        val perPhaseCounter = mutableMapOf<Long, Int>()
        return raw.mapIndexed { idx, (phaseNum, title, done) ->
            val count = (perPhaseCounter[phaseNum] ?: 0) + 1
            perPhaseCounter[phaseNum] = count
            val phaseSuffix = phaseNum.toString().padStart(2, '0')
            SeedChecklistSpec(
                id = "item_p${phaseSuffix}_$count",
                phaseNumber = phaseNum,
                title = title,
                completed = done,
                orderIndex = idx.toLong(),
            )
        }
    }

    private suspend fun ensureRoadmapChecklistSeeded(uid: String) {
        val existingCheck = userDoc(uid).collection("roadmapItems").limit(1).get().await()
        if (!existingCheck.isEmpty) return

        val seedChecklist = buildSeedRoadmapChecklist()
        val now = FieldValue.serverTimestamp()
        val batch = db.batch()
        val roadmapRef = userDoc(uid).collection("roadmapItems")
        seedChecklist.forEach { item ->
            batch.set(
                roadmapRef.document(item.id),
                mapOf(
                    "phaseNumber" to item.phaseNumber,
                    "title" to item.title,
                    "completed" to item.completed,
                    "orderIndex" to item.orderIndex,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
        }
        val phasesRef = userDoc(uid).collection("phases")
        for (phaseNum in 1L..10L) {
            val phaseId = "phase_${phaseNum.toString().padStart(2, '0')}"
            val phaseItems = seedChecklist.filter { it.phaseNumber == phaseNum }
            batch.update(
                phasesRef.document(phaseId),
                mapOf(
                    "completedTopics" to phaseItems.count { it.completed }.toLong(),
                    "totalTopics" to phaseItems.size.toLong().coerceAtLeast(1L),
                    "updatedAt" to now,
                ),
            )
        }
        batch.update(
            userDoc(uid),
            mapOf(
                "topicsCompleted" to seedChecklist.count { it.completed }.toLong(),
                "totalTopics" to seedChecklist.size.toLong(),
                "updatedAt" to now,
            ),
        )
        batch.commit().await()
    }

    suspend fun addTimetableSlot(
        userId: String,
        timeRange: String,
        activity: String,
        status: String,
        orderIndex: Long,
    ): Result<Unit> {
        val cleanRange = timeRange.trim()
        val cleanActivity = activity.trim()
        val validStatus = if (status in listOf("Completed", "In Progress", "Break", "Upcoming")) status else "Upcoming"
        val clampedOrder = orderIndex.coerceIn(0L, 50L)
        val path = "users/$userId/timetableSlots"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanRange.isNotEmpty() && cleanRange.length <= 40) {
                "Time range must be between 1 and 40 characters."
            }
            require(cleanActivity.isNotEmpty() && cleanActivity.length <= 160) {
                "Activity must be between 1 and 160 characters."
            }
            userDoc(uid).collection("timetableSlots").document()
                .set(
                    mapOf(
                        "timeRange" to cleanRange,
                        "activity" to cleanActivity,
                        "status" to validStatus,
                        "orderIndex" to clampedOrder,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTimetableSlot(
        userId: String,
        slotId: String,
        activity: String,
        status: String,
        timeRange: String? = null,
    ): Result<Unit> {
        val cleanActivity = activity.trim()
        val cleanTimeRange = timeRange?.trim()
        val validStatus = if (status in listOf("Completed", "In Progress", "Break", "Upcoming")) status else "Upcoming"
        val path = "users/$userId/timetableSlots/$slotId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(slotId.isNotBlank())
            require(cleanActivity.isNotEmpty() && cleanActivity.length <= 160)
            val updates = mutableMapOf<String, Any>(
                "activity" to cleanActivity,
                "status" to validStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanTimeRange != null) {
                require(cleanTimeRange.isNotEmpty() && cleanTimeRange.length <= 40)
                updates["timeRange"] = cleanTimeRange
            }
            userDoc(uid).collection("timetableSlots").document(slotId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableSlot(userId: String, slotId: String): Result<Unit> {
        val path = "users/$userId/timetableSlots/$slotId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(slotId.isNotBlank())
            userDoc(uid).collection("timetableSlots").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoadmapItem(
        userId: String,
        itemId: String,
        phaseId: String,
        completed: Boolean,
        newPhaseCompletedCount: Long,
        topicsDelta: Long,
        xpDelta: Long,
    ): Result<Unit> {
        val path = "users/$userId/roadmapItems/$itemId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(itemId.isNotBlank() && phaseId.isNotBlank())
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("roadmapItems").document(itemId),
                mapOf(
                    "completed" to completed,
                    "updatedAt" to now,
                ),
            )
            batch.update(
                userDoc(uid).collection("phases").document(phaseId),
                mapOf(
                    "completedTopics" to newPhaseCompletedCount.coerceAtLeast(0L),
                    "updatedAt" to now,
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "topicsCompleted" to FieldValue.increment(topicsDelta),
                    "xpEarned" to FieldValue.increment(xpDelta),
                    "updatedAt" to now,
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addRoadmapItem(
        userId: String,
        phaseNumber: Long,
        phaseId: String,
        title: String,
        newPhaseTotalTopics: Long,
        nextOrderIndex: Long,
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val path = "users/$userId/roadmapItems"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(phaseNumber in 1L..10L)
            require(phaseId.isNotBlank())
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160)
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val docRef = userDoc(uid).collection("roadmapItems").document()
            batch.set(
                docRef,
                mapOf(
                    "phaseNumber" to phaseNumber,
                    "title" to cleanTitle,
                    "completed" to false,
                    "orderIndex" to nextOrderIndex.coerceIn(0L, 500L),
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            batch.update(
                userDoc(uid).collection("phases").document(phaseId),
                mapOf(
                    "totalTopics" to newPhaseTotalTopics.coerceIn(1L, 500L),
                    "updatedAt" to now,
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "totalTopics" to FieldValue.increment(1L),
                    "updatedAt" to now,
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePhaseTopics(
        userId: String,
        phaseId: String,
        newCompletedTopics: Long,
        totalTopicsDelta: Long,
    ): Result<Unit> {
        val path = "users/$userId/phases/$phaseId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(phaseId.isNotBlank())
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("phases").document(phaseId),
                mapOf(
                    "completedTopics" to newCompletedTopics,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "topicsCompleted" to FieldValue.increment(totalTopicsDelta),
                    "xpEarned" to FieldValue.increment(totalTopicsDelta * 25L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectProgress(
        userId: String,
        projectId: String,
        progressPercent: Long,
    ): Result<Unit> {
        val clamped = progressPercent.coerceIn(0L, 100L)
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(projectId.isNotBlank())
            userDoc(uid).collection("projects").document(projectId)
                .update(
                    mapOf(
                        "progressPercent" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addProject(
        userId: String,
        title: String,
        techStack: String,
    ): Result<Unit> {
        val cleanTitle = title.trim()
        val cleanStack = techStack.trim().ifEmpty { "Python" }.take(120)
        val path = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 120)
            userDoc(uid).collection("projects").document()
                .set(
                    mapOf(
                        "title" to cleanTitle,
                        "techStack" to cleanStack,
                        "progressPercent" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeAssessment(
        userId: String,
        assessmentId: String,
        scorePercent: Long,
    ): Result<Unit> {
        val clampedScore = scorePercent.coerceIn(0L, 100L)
        val path = "users/$userId/assessments/$assessmentId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("assessments").document(assessmentId),
                mapOf(
                    "completed" to true,
                    "scorePercent" to clampedScore,
                    "badgeLabel" to "${clampedScore}%",
                    "badgeTone" to "success",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "quizzesTaken" to FieldValue.increment(1L),
                    "xpEarned" to FieldValue.increment(50L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logFocusSession(
        userId: String,
        minutesFocused: Int,
        topicNote: String,
        completedSlotId: String? = null,
    ): Result<Unit> {
        val hours = (minutesFocused.coerceIn(1, 480) / 60.0)
        val roundedHours = kotlin.math.round(hours * 10.0) / 10.0
        val cleanNote = topicNote.trim().ifEmpty { "Focus Session (${minutesFocused}m)" }.take(180)
        val path = "users/$userId/activities"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val slotDocToComplete = completedSlotId?.takeIf { it.isNotBlank() }?.let { slotId ->
                val ref = userDoc(uid).collection("timetableSlots").document(slotId)
                if (ref.get().await().exists()) ref else null
            }
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            val actDoc = userDoc(uid).collection("activities").document()
            batch.set(
                actDoc,
                mapOf(
                    "description" to cleanNote,
                    "timeLabel" to "Just now",
                    "iconType" to "timer",
                    "hoursLogged" to roundedHours,
                    "createdAt" to now,
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "focusedHoursTotal" to FieldValue.increment(roundedHours),
                    "xpEarned" to FieldValue.increment((minutesFocused * 2L)),
                    "updatedAt" to now,
                ),
            )
            if (slotDocToComplete != null) {
                batch.update(
                    slotDocToComplete,
                    mapOf(
                        "status" to "Completed",
                        "updatedAt" to now,
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            userDoc(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private data class SeedFlashcardSpec(
        val id: String,
        val question: String,
        val answer: String,
        val codeSnippet: String,
        val topicTag: String,
        val phaseNumber: Long,
    )

    private fun buildSeedFlashcards(): List<SeedFlashcardSpec> = listOf(
        SeedFlashcardSpec(
            id = "fc_seed_1",
            question = "Why use @functools.wraps(fn) when writing a Python decorator?",
            answer = "It copies the wrapped function's __name__, __doc__, and type metadata onto the wrapper so debugging, help(), and test runners preserve original identity.",
            codeSnippet = "from functools import wraps\n\ndef trace(fn):\n    @wraps(fn)\n    def wrapper(*args, **kwargs):\n        return fn(*args, **kwargs)\n    return wrapper",
            topicTag = "Python OOP & Decorators",
            phaseNumber = 1L,
        ),
        SeedFlashcardSpec(
            id = "fc_seed_2",
            question = "When does the sliding window technique reduce an O(n^2) subarray search to O(n)?",
            answer = "When the window validity condition is monotonic as the right pointer expands and the left pointer shrinks, so each element enters and leaves the window at most once.",
            codeSnippet = "left = 0\nfor right, val in enumerate(nums):\n    cur += val\n    while cur > target:\n        cur -= nums[left]\n        left += 1",
            topicTag = "DSA Sliding Window",
            phaseNumber = 2L,
        ),
        SeedFlashcardSpec(
            id = "fc_seed_3",
            question = "How does RANK() differ from DENSE_RANK() and ROW_NUMBER() in SQL window functions?",
            answer = "ROW_NUMBER() assigns unique sequential numbers even for ties; RANK() leaves gaps after ties (1, 1, 3); DENSE_RANK() leaves no gaps (1, 1, 2).",
            codeSnippet = "SELECT name, score,\n  DENSE_RANK() OVER (ORDER BY score DESC) AS rnk\nFROM mock_tests;",
            topicTag = "SQL Window Functions",
            phaseNumber = 3L,
        ),
        SeedFlashcardSpec(
            id = "fc_seed_4",
            question = "What is the Bias-Variance Tradeoff in supervised machine learning?",
            answer = "High bias means the model is too simple and underfits true signal; high variance means it overfits training noise. Regularization and cross-validation balance both to minimize test error.",
            codeSnippet = "",
            topicTag = "ML Fundamentals",
            phaseNumber = 5L,
        ),
        SeedFlashcardSpec(
            id = "fc_seed_5",
            question = "Why must you call optimizer.zero_grad() before loss.backward() in a PyTorch training loop?",
            answer = "PyTorch accumulates gradients in tensor.grad by default across backward() calls. Clearing gradients each batch prevents stale gradients from earlier steps corrupting the update.",
            codeSnippet = "optimizer.zero_grad()\nloss = criterion(model(x), y)\nloss.backward()\noptimizer.step()",
            topicTag = "PyTorch Autograd",
            phaseNumber = 6L,
        ),
        SeedFlashcardSpec(
            id = "fc_seed_6",
            question = "Why divide attention dot products by sqrt(d_k) in Scaled Dot-Product Attention?",
            answer = "Large dot products push softmax into regions with tiny gradients. Scaling by sqrt(d_k) keeps variance near 1 so gradients flow smoothly during backpropagation.",
            codeSnippet = "scores = (q @ k.transpose(-2, -1)) / math.sqrt(d_k)\nattn = torch.softmax(scores, dim=-1) @ v",
            topicTag = "Transformers",
            phaseNumber = 6L,
        ),
    )

    private suspend fun ensureFlashcardsSeeded(uid: String) {
        val existingCheck = userDoc(uid).collection("flashcards").limit(1).get().await()
        if (!existingCheck.isEmpty) return

        val now = FieldValue.serverTimestamp()
        val nowMillis = System.currentTimeMillis()
        val batch = db.batch()
        val flashcardsRef = userDoc(uid).collection("flashcards")
        buildSeedFlashcards().forEachIndexed { idx, spec ->
            batch.set(
                flashcardsRef.document(spec.id),
                mapOf(
                    "question" to spec.question,
                    "answer" to spec.answer,
                    "codeSnippet" to spec.codeSnippet,
                    "topicTag" to spec.topicTag,
                    "phaseNumber" to spec.phaseNumber,
                    "easeFactor" to 2.5,
                    "intervalDays" to 0L,
                    "repetitions" to 0L,
                    "lapses" to 0L,
                    "dueAtMillis" to (nowMillis - (6 - idx) * 60_000L).coerceAtLeast(0L),
                    "lastReviewedAtMillis" to 0L,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
        }
        batch.commit().await()
    }

    suspend fun saveGeneratedFlashcards(
        userId: String,
        drafts: List<GeneratedFlashcardDraft>,
        phaseNumber: Long,
    ): Result<Int> {
        val path = "users/$userId/flashcards"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val clampedPhase = phaseNumber.coerceIn(0L, 10L)
            val now = FieldValue.serverTimestamp()
            val nowMillis = System.currentTimeMillis()
            val batch = db.batch()
            val ref = userDoc(uid).collection("flashcards")
            var savedCount = 0
            drafts.take(15).forEachIndexed { idx, draft ->
                val q = draft.question.trim().take(400)
                val a = draft.answer.trim().take(1200)
                val snippet = draft.codeSnippet.trim().take(1200)
                val tag = draft.topicTag.trim().ifEmpty { "AI/ML" }.take(60)
                if (q.isNotEmpty() && a.isNotEmpty()) {
                    batch.set(
                        ref.document(),
                        mapOf(
                            "question" to q,
                            "answer" to a,
                            "codeSnippet" to snippet,
                            "topicTag" to tag,
                            "phaseNumber" to clampedPhase,
                            "easeFactor" to 2.5,
                            "intervalDays" to 0L,
                            "repetitions" to 0L,
                            "lapses" to 0L,
                            "dueAtMillis" to (nowMillis + idx),
                            "lastReviewedAtMillis" to 0L,
                            "createdAt" to now,
                            "updatedAt" to now,
                        ),
                    )
                    savedCount++
                }
            }
            if (savedCount > 0) {
                batch.commit().await()
            }
            Result.success(savedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewFlashcard(
        userId: String,
        cardId: String,
        reviewResult: Sm2ReviewResult,
        nowMillis: Long,
    ): Result<Unit> {
        val path = "users/$userId/flashcards/$cardId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cardId.isNotBlank())
            val now = FieldValue.serverTimestamp()
            val batch = db.batch()
            batch.update(
                userDoc(uid).collection("flashcards").document(cardId),
                mapOf(
                    "easeFactor" to reviewResult.easeFactor.coerceIn(1.3, 5.0),
                    "intervalDays" to reviewResult.intervalDays.coerceIn(0L, 3650L),
                    "repetitions" to reviewResult.repetitions.coerceIn(0L, 1000L),
                    "lapses" to reviewResult.lapses.coerceIn(0L, 1000L),
                    "dueAtMillis" to reviewResult.dueAtMillis.coerceAtLeast(0L),
                    "lastReviewedAtMillis" to nowMillis.coerceAtLeast(0L),
                    "updatedAt" to now,
                ),
            )
            batch.update(
                userDoc(uid),
                mapOf(
                    "xpEarned" to FieldValue.increment(10L),
                    "updatedAt" to now,
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFlashcard(userId: String, cardId: String): Result<Unit> {
        val path = "users/$userId/flashcards/$cardId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(cardId.isNotBlank())
            userDoc(uid).collection("flashcards").document(cardId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
