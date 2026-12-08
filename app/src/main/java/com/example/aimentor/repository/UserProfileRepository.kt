package com.example.aimentor.repository

import android.content.Context
import com.example.aimentor.data.local.AppConfig
import com.example.aimentor.data.local.SecurePrefsFactory
import com.example.aimentor.data.model.EducationLevel
import com.example.aimentor.data.model.ExplanationStyle
import com.example.aimentor.data.model.ProfileLoadState
import com.example.aimentor.data.model.StudySubject
import com.example.aimentor.data.model.UserStudyProfile
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * File: UserProfileRepository.kt
 * Tầng: Repository — lưu và đồng bộ thông tin thiết lập lần đầu (cấp học, môn học, kiểu giải thích)
 * lên Cloud Firestore theo `uid` và lưu bản sao cục bộ để bỏ qua bước thiết lập ở các lần sau.
 * Liên quan tới: `UserProfileModels.kt`, `OnboardingViewModel.kt`, `AppConfig.kt`.
 */
interface UserProfileRepository {

    /** Luồng trạng thái tải hồ sơ học tập hiện tại. */
    val profileState: StateFlow<ProfileLoadState>

    /**
     * Tải hồ sơ theo `uid`: ưu tiên kiểm tra dữ liệu đã lưu trên máy và đồng bộ với Firestore nếu có.
     *
     * @param uid Mã người dùng đang đăng nhập.
     */
    suspend fun loadProfile(uid: String)

    /**
     * Lưu hồ sơ học tập vào máy và đẩy lên Firestore (nếu đã cấu hình Firebase).
     *
     * @param profile Hồ sơ đầy đủ sau khi người dùng chọn xong hoặc sửa trong Cài đặt.
     * @return `Result.success` nếu lưu thành công, ngược lại `Result.failure`.
     */
    suspend fun saveProfile(profile: UserStudyProfile): Result<Unit>

    /** Đặt lại trạng thái về `Loading` khi người dùng đăng xuất để tránh lộ dữ liệu giữa 2 tài khoản. */
    fun resetSession()
}

/**
 * Triển khai [UserProfileRepository] kết hợp lưu cục bộ (SharedPreferences) và Cloud Firestore.
 *
 * Lý do thiết kế:
 * - Lưu cục bộ theo từng `uid` giúp các lần mở app sau hoặc khi mất mạng vẫn biết ngay user đã
 *   thiết lập lần đầu hay chưa mà không phải chờ mạng.
 * - Khi có `google-services.json`, mọi thay đổi được đồng bộ lên collection `users/{uid}` trên
 *   Firestore để đổi máy vẫn giữ nguyên cấu hình.
 *
 * @param context Context ứng dụng.
 */
class HybridUserProfileRepository(context: Context) : UserProfileRepository {

    private val appContext = context.applicationContext
    private val prefs = SecurePrefsFactory.create(appContext, PREFS_NAME)

    private val firestore: FirebaseFirestore? = if (
        AppConfig.hasGoogleServices &&
        runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)
    ) {
        runCatching { FirebaseFirestore.getInstance() }.getOrNull()
    } else {
        null
    }

    private val _profileState = MutableStateFlow<ProfileLoadState>(ProfileLoadState.Loading)
    override val profileState: StateFlow<ProfileLoadState> = _profileState.asStateFlow()

    /**
     * Tải hồ sơ của `uid`. Nếu bản cục bộ đã hoàn tất thì cho vào app ngay, đồng thời vẫn thử
     * đồng bộ từ Firestore nếu có kết nối.
     */
    override suspend fun loadProfile(uid: String) = withContext(Dispatchers.IO) {
        _profileState.value = ProfileLoadState.Loading

        val localProfile = readLocalProfile(uid)
        if (localProfile != null && localProfile.onboardingCompleted) {
            _profileState.value = ProfileLoadState.Completed(localProfile)
        }

        if (firestore != null) {
            val remoteResult = runCatching {
                val snapshot = firestore.collection(COLLECTION_USERS).document(uid).get().await()
                if (snapshot.exists() && snapshot.getBoolean(FIELD_ONBOARDING_COMPLETED) == true) {
                    val levelName = snapshot.getString(FIELD_EDUCATION_LEVEL)
                    val styleName = snapshot.getString(FIELD_EXPLANATION_STYLE)
                    val subjectNames = (snapshot.get(FIELD_SUBJECTS) as? List<*>)
                        ?.mapNotNull { it as? String }
                        .orEmpty()

                    UserStudyProfile(
                        uid = uid,
                        educationLevel = parseEnum(levelName, EducationLevel.HIGH_SCHOOL),
                        subjects = subjectNames.mapNotNull { name ->
                            runCatching { StudySubject.valueOf(name) }.getOrNull()
                        }.ifEmpty { listOf(StudySubject.MATH) },
                        explanationStyle = parseEnum(styleName, ExplanationStyle.STEP_BY_STEP),
                        onboardingCompleted = true
                    )
                } else {
                    null
                }
            }.getOrNull()

            if (remoteResult != null) {
                saveLocalProfile(remoteResult)
                _profileState.value = ProfileLoadState.Completed(remoteResult)
                return@withContext
            }
        }

        if (localProfile == null || !localProfile.onboardingCompleted) {
            _profileState.value = ProfileLoadState.NeedsOnboarding
        }
    }

    /**
     * Lưu hồ sơ mới vào SharedPreferences và đồng bộ lên Firestore (`SetOptions.merge()`).
     * Dùng `merge()` để không ghi đè mất các trường khác như XP hay biệt danh ở Giai đoạn 9.
     */
    override suspend fun saveProfile(profile: UserStudyProfile): Result<Unit> =
        withContext(Dispatchers.IO) {
            val completedProfile = profile.copy(onboardingCompleted = true)
            saveLocalProfile(completedProfile)

            if (firestore != null) {
                val remoteWrite = runCatching {
                    val data = mapOf(
                        FIELD_EDUCATION_LEVEL to completedProfile.educationLevel.name,
                        FIELD_SUBJECTS to completedProfile.subjects.map { it.name },
                        FIELD_EXPLANATION_STYLE to completedProfile.explanationStyle.name,
                        FIELD_ONBOARDING_COMPLETED to true,
                        FIELD_UPDATED_AT to System.currentTimeMillis()
                    )
                    firestore.collection(COLLECTION_USERS)
                        .document(completedProfile.uid)
                        .set(data, SetOptions.merge())
                        .await()
                }
                if (remoteWrite.isFailure) {
                    // Dù mạng chập chờn chưa đẩy được lên Firestore, bản cục bộ đã lưu xong nên
                    // học sinh vẫn có thể vào học tiếp ngay lập tức.
                    _profileState.value = ProfileLoadState.Completed(completedProfile)
                    return@withContext Result.success(Unit)
                }
            }

            _profileState.value = ProfileLoadState.Completed(completedProfile)
            Result.success(Unit)
        }

    /** Đặt lại state khi đăng xuất để tài khoản tiếp theo đăng nhập sẽ tải lại từ đầu. */
    override fun resetSession() {
        _profileState.value = ProfileLoadState.Loading
    }

    private fun readLocalProfile(uid: String): UserStudyProfile? {
        val raw = prefs.getString(profileKey(uid), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val subjectsArray = obj.optJSONArray(FIELD_SUBJECTS) ?: JSONArray()
            val subjects = buildList {
                for (i in 0 until subjectsArray.length()) {
                    val name = subjectsArray.optString(i)
                    runCatching { StudySubject.valueOf(name) }.getOrNull()?.let { add(it) }
                }
            }.ifEmpty { listOf(StudySubject.MATH) }

            UserStudyProfile(
                uid = uid,
                educationLevel = parseEnum(
                    obj.optString(FIELD_EDUCATION_LEVEL),
                    EducationLevel.HIGH_SCHOOL
                ),
                subjects = subjects,
                explanationStyle = parseEnum(
                    obj.optString(FIELD_EXPLANATION_STYLE),
                    ExplanationStyle.STEP_BY_STEP
                ),
                onboardingCompleted = obj.optBoolean(FIELD_ONBOARDING_COMPLETED, false)
            )
        }.getOrNull()
    }

    private fun saveLocalProfile(profile: UserStudyProfile) {
        val subjectsArray = JSONArray().apply {
            profile.subjects.forEach { put(it.name) }
        }
        val json = JSONObject().apply {
            put(FIELD_EDUCATION_LEVEL, profile.educationLevel.name)
            put(FIELD_SUBJECTS, subjectsArray)
            put(FIELD_EXPLANATION_STYLE, profile.explanationStyle.name)
            put(FIELD_ONBOARDING_COMPLETED, profile.onboardingCompleted)
        }
        prefs.edit().putString(profileKey(profile.uid), json.toString()).apply()
    }

    private fun profileKey(uid: String): String = "profile_$uid"

    private inline fun <reified T : Enum<T>> parseEnum(value: String?, default: T): T {
        if (value.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
    }

    private companion object {
        const val PREFS_NAME = "ai_mentor_profiles"
        const val COLLECTION_USERS = "users"
        const val FIELD_EDUCATION_LEVEL = "educationLevel"
        const val FIELD_SUBJECTS = "subjects"
        const val FIELD_EXPLANATION_STYLE = "explanationStyle"
        const val FIELD_ONBOARDING_COMPLETED = "onboardingCompleted"
        const val FIELD_UPDATED_AT = "updatedAt"
    }
}
