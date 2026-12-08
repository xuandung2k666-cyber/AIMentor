/**
 * GamificationRepository.kt — Tầng Repository
 *
 * Mục đích: Quản lý cộng XP, lưu lịch sử XP vào Room (`user_xp`), lưu biệt danh & avatar
 * cục bộ theo `uid`, đồng bộ bảng xếp hạng ẩn danh lên Firestore `leaderboard/{uid}`
 * và đọc Top 20 toàn cầu.
 *
 * Bảo mật:
 * - Bảng xếp hạng chỉ ghi `nickname`, `totalXp`, `level`, `avatarEmoji`, tuyệt đối không ghi email.
 * - Khi chưa có `google-services.json` hoặc mất mạng, tự trả về bảng xếp hạng mẫu kết hợp user hiện tại.
 *
 * Liên quan tới: `UserXpDao.kt`, `XpCalculator.kt`, `GamificationModels.kt`, `ProgressViewModel.kt`.
 */
package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.BuildConfig
import com.example.aimentor.data.local.db.AppDatabase
import com.example.aimentor.data.local.db.UserXpEntity
import com.example.aimentor.data.model.GamificationSummary
import com.example.aimentor.data.model.LeaderboardEntry
import com.example.aimentor.data.model.StudyAvatar
import com.example.aimentor.data.model.XpCalculator
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Interface quản lý Gamification (XP, Cấp độ, Biệt danh, Avatar, Bảng xếp hạng).
 */
interface GamificationRepository {
    suspend fun awardXp(uid: String, eventType: String, xpEarned: Int)
    suspend fun getSummary(uid: String): GamificationSummary
    suspend fun getGlobalLeaderboard(currentUid: String): List<LeaderboardEntry>
    fun getNickname(uid: String): String
    fun setNickname(uid: String, nickname: String)
    fun getSelectedAvatar(uid: String): StudyAvatar
    fun setSelectedAvatar(uid: String, avatar: StudyAvatar)
}

/**
 * Triển khai chuẩn dùng Room (`UserXpDao`) + SharedPreferences + Cloud Firestore.
 */
class RoomGamificationRepository(context: Context) : GamificationRepository {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val xpDao = db.userXpDao()
    private val qaDao = db.qaDao()
    private val quizResultDao = db.quizResultDao()

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val firestore: FirebaseFirestore? by lazy {
        if (BuildConfig.HAS_GOOGLE_SERVICES) {
            try { FirebaseFirestore.getInstance() } catch (e: Exception) { null }
        } else null
    }

    override suspend fun awardXp(uid: String, eventType: String, xpEarned: Int) {
        if (uid.isBlank() || xpEarned <= 0) return

        // 1. Lưu sự kiện cộng XP vào Room trước
        xpDao.insert(
            UserXpEntity(
                id = UUID.randomUUID().toString(),
                uid = uid,
                eventType = eventType,
                xpEarned = xpEarned
            )
        )

        // 2. Đồng bộ tổng XP mới nhất lên bảng xếp hạng ẩn danh Firestore (nếu có)
        syncLeaderboardToFirestore(uid)
    }

    override suspend fun getSummary(uid: String): GamificationSummary {
        if (uid.isBlank()) return GamificationSummary()

        val totalXp = xpDao.getTotalXp(uid) ?: 0L
        val totalQuestions = qaDao.countByUid(uid)
        val quizCount = quizResultDao.countByUid(uid)
        val level = XpCalculator.calculateLevel(totalXp)

        return GamificationSummary(
            totalXp = totalXp,
            level = level,
            xpInCurrentLevel = XpCalculator.xpInCurrentLevel(totalXp),
            xpForNextLevel = XpCalculator.XP_PER_LEVEL,
            nickname = getNickname(uid),
            selectedAvatar = getSelectedAvatar(uid),
            unlockedBadges = XpCalculator.unlockedBadges(totalXp, totalQuestions, quizCount),
            unlockedAvatars = XpCalculator.unlockedAvatars(level)
        )
    }

    override suspend fun getGlobalLeaderboard(currentUid: String): List<LeaderboardEntry> {
        val fs = firestore
        if (fs != null) {
            val remote = runCatching {
                fs.collection(COLLECTION_LEADERBOARD)
                    .orderBy("totalXp", Query.Direction.DESCENDING)
                    .limit(20)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        val nickname = doc.getString("nickname") ?: return@mapNotNull null
                        val xp = doc.getLong("totalXp") ?: 0L
                        val level = (doc.getLong("level") ?: 1L).toInt()
                        val emoji = doc.getString("avatarEmoji") ?: StudyAvatar.OWL.emoji
                        LeaderboardEntry(
                            uid = doc.id,
                            nickname = nickname,
                            totalXp = xp,
                            level = level,
                            avatarEmoji = emoji
                        )
                    }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return remote
        }

        // Dữ liệu mẫu ẩn danh khi chưa cấu hình Firebase hoặc chưa có mạng, ghép cùng user hiện tại
        val mySummary = getSummary(currentUid)
        val sampleEntries = listOf(
            LeaderboardEntry("sample_1", "Cú Đêm Chăm Chỉ", 340L, 4, "🔬"),
            LeaderboardEntry("sample_2", "Phi Hành Gia Toán Học", 210L, 3, "🚀"),
            LeaderboardEntry("sample_3", "Bạn Học Bách Khoa", 120L, 2, "🚀"),
            LeaderboardEntry(currentUid, mySummary.nickname, mySummary.totalXp, mySummary.level, mySummary.selectedAvatar.emoji)
        )
        return sampleEntries
            .distinctBy { it.uid }
            .sortedByDescending { it.totalXp }
    }

    override fun getNickname(uid: String): String {
        val saved = prefs.getString(KEY_NICKNAME_PREFIX + uid, null)
        if (!saved.isNullOrBlank()) return saved
        val shortSuffix = uid.takeLast(4).ifBlank { "0001" }
        return "Học sinh #$shortSuffix"
    }

    override fun setNickname(uid: String, nickname: String) {
        if (uid.isBlank()) return
        val clean = nickname.trim().take(24)
        if (clean.isNotEmpty()) {
            prefs.edit().putString(KEY_NICKNAME_PREFIX + uid, clean).apply()
        }
    }

    override fun getSelectedAvatar(uid: String): StudyAvatar {
        val name = prefs.getString(KEY_AVATAR_PREFIX + uid, StudyAvatar.OWL.name)
        return runCatching { StudyAvatar.valueOf(name ?: StudyAvatar.OWL.name) }
            .getOrDefault(StudyAvatar.OWL)
    }

    override fun setSelectedAvatar(uid: String, avatar: StudyAvatar) {
        if (uid.isBlank()) return
        prefs.edit().putString(KEY_AVATAR_PREFIX + uid, avatar.name).apply()
    }

    private suspend fun syncLeaderboardToFirestore(uid: String) {
        val fs = firestore ?: return
        runCatching {
            val totalXp = xpDao.getTotalXp(uid) ?: 0L
            val level = XpCalculator.calculateLevel(totalXp)
            val data = mapOf(
                "nickname" to getNickname(uid),
                "totalXp" to totalXp,
                "level" to level,
                "avatarEmoji" to getSelectedAvatar(uid).emoji,
                "updatedAt" to System.currentTimeMillis()
            )
            fs.collection(COLLECTION_LEADERBOARD)
                .document(uid)
                .set(data, SetOptions.merge())
                .await()
        }
    }

    private companion object {
        const val PREFS_NAME = "gamification_prefs"
        const val KEY_NICKNAME_PREFIX = "nickname_"
        const val KEY_AVATAR_PREFIX = "avatar_"
        const val COLLECTION_LEADERBOARD = "leaderboard"
    }
}
