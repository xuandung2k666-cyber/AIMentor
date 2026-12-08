/**
 * AppDatabase.kt — Tầng Data / Room
 *
 * Mục đích: Lớp trung tâm của Room Database — kết nối tất cả Entity và DAO.
 * Singleton Pattern: chỉ tồn tại 1 instance trong suốt vòng đời app,
 * tránh tạo nhiều connection DB dư thừa.
 *
 * Thuật ngữ:
 * - Room Database: lớp bọc (wrapper) quanh SQLite, cung cấp API Kotlin-friendly
 * - Entity: class Kotlin ↔ bảng (table) trong SQLite
 * - DAO: interface chứa các hàm truy vấn (SELECT, INSERT, UPDATE, DELETE)
 * - Singleton: pattern thiết kế đảm bảo chỉ có 1 object được tạo ra
 *
 * Lý do Singleton: SQLite không hỗ trợ nhiều connection song song an toàn.
 * Dùng @Volatile và synchronized() để thread-safe trong môi trường coroutine.
 *
 * Liên quan: QaEntity, QuizResultEntity, CacheLogEntity, UserXpEntity
 *            QaDao, QuizResultDao, CacheLogDao, UserXpDao
 *            QaRepository.kt, PracticeRepository.kt, GamificationRepository.kt
 */
package com.example.aimentor.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Database Room của app AI Study Mentor.
 *
 * @Database: annotation khai báo đây là Room database
 * entities: danh sách tất cả các bảng (table)
 * version: phiên bản schema — phải tăng lên khi thêm/xóa/sửa bảng
 * exportSchema: false → không xuất file JSON schema (đơn giản hóa cho project học tập)
 *
 * @TypeConverters(Converters::class): đăng ký class chuyển đổi kiểu dữ liệu phức tạp
 * (như List<String>) sang kiểu Room hỗ trợ.
 */
@Database(
    entities = [
        QaEntity::class,
        QuizResultEntity::class,
        CacheLogEntity::class,
        UserXpEntity::class,
        AccountEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    /** Lấy DAO cho bảng qa_history */
    abstract fun qaDao(): QaDao

    /** Lấy DAO cho bảng quiz_results */
    abstract fun quizResultDao(): QuizResultDao

    /** Lấy DAO cho bảng cache_log */
    abstract fun cacheLogDao(): CacheLogDao

    /** Lấy DAO cho bảng user_xp */
    abstract fun userXpDao(): UserXpDao

    /** Lấy DAO cho bảng system_accounts */
    abstract fun accountDao(): AccountDao

    /**
     * Companion object — chứa hàm static getInstance() để lấy Singleton.
     *
     * @Volatile: đảm bảo giá trị INSTANCE luôn được đọc từ bộ nhớ chính,
     * không bị cache trong CPU register — quan trọng khi nhiều thread cùng đọc.
     *
     * synchronized(this): chỉ 1 thread được tạo database tại 1 thời điểm.
     * Dùng "double-checked locking" pattern: kiểm tra null 2 lần để tránh
     * overhead synchronized khi INSTANCE đã tồn tại.
     */
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Lấy singleton instance của AppDatabase.
         * Tạo database lần đầu nếu chưa có, tái dùng nếu đã có.
         *
         * @param context ApplicationContext — không dùng Activity context để tránh memory leak
         * @return AppDatabase instance duy nhất
         */
        fun getInstance(context: Context): AppDatabase {
            // Kiểm tra lần 1: tránh vào synchronized block nếu đã có instance
            return INSTANCE ?: synchronized(this) {
                // Kiểm tra lần 2: đảm bảo thread khác chưa tạo instance trong lúc chờ
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        /**
         * Tạo database mới với Room.databaseBuilder.
         * "ai_mentor_db" = tên file SQLite trên thiết bị.
         * fallbackToDestructiveMigration(): nếu schema thay đổi (version tăng),
         * xóa và tạo lại DB thay vì crash — phù hợp cho môi trường phát triển.
         *
         * CẢNH BÁO: Trong production, nên dùng addMigrations() để giữ dữ liệu.
         */
        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext, // dùng ApplicationContext
                AppDatabase::class.java,
                "ai_mentor_db"
            )
            .fallbackToDestructiveMigration(dropAllTables = true) // dev-only: xóa DB khi schema đổi
            .build()
        }
    }
}
