/**
 * Converters.kt — Tầng Data / Room
 *
 * Mục đích: Room chỉ lưu được các kiểu nguyên thủy (Int, String, Long...).
 * File này khai báo các hàm chuyển đổi (TypeConverter) giúp Room serialize/deserialize
 * các kiểu phức tạp như List<String> sang String JSON và ngược lại.
 *
 * Liên quan: AppDatabase.kt (đăng ký Converters), QaEntity.kt (dùng List<String>)
 *
 * Lý do thiết kế: Thay vì tạo bảng quan hệ nhiều-nhiều phức tạp cho FollowUp outputs,
 * ta lưu dạng JSON string — đơn giản hơn, đủ dùng cho app cỡ nhỏ.
 */
package com.example.aimentor.data.local.db

import androidx.room.TypeConverter

/**
 * Lớp chứa các TypeConverter cho Room Database.
 * Room sẽ tự động tìm và dùng các hàm này khi cần serialize/deserialize.
 */
class Converters {

    /**
     * Chuyển List<String> thành String JSON để lưu vào SQLite.
     * Ví dụ: ["A", "B"] → "A|||B"
     * @param list danh sách chuỗi (nullable)
     * @return chuỗi nối bằng dấu phân cách, hoặc null nếu list null
     */
    @TypeConverter
    fun fromStringList(list: List<String>?): String? {
        return list?.joinToString(separator = "|||")
    }

    /**
     * Chuyển String JSON trở lại List<String> khi đọc từ SQLite.
     * @param value chuỗi nối (nullable)
     * @return danh sách chuỗi, hoặc danh sách rỗng nếu value null/rỗng
     */
    @TypeConverter
    fun toStringList(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split("|||")
    }
}
