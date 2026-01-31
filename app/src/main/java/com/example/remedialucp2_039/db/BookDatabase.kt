package com.example.remedialucp2_039.db

@Database(
    entities = [
        Book::class,
        BookCopy::class,
        Author::class,
        Category::class,
        BookAuthorCrossRef::class,
        BookCategoryCrossRef::class,
        AuditLog::class,
        BorrowRecord::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class BookDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun authorDao(): AuthorDao
    abstract fun categoryDao(): CategoryDao
    abstract fun auditDao(): AuditDao
}

@Entity(tableName = "books")
data class Book(
    @PrimaryKey(autoGenerate = true)
    val bookId: Long = 0,
    val title: String,
    val isbn: String,
    val publisher: String,
    val publicationYear: Int,
    val description: String,
    @Embedded
    val metadata: BookMetadata = BookMetadata(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class BookMetadata(
    val language: String = "Indonesia",
    val pageCount: Int = 0,
    val edition: String = "1st",
    val coverType: String = "Soft Cover"
)

@Entity(tableName = "book_copies")
data class BookCopy(
    @PrimaryKey
    val copyId: String, // Format: ISBN-001, ISBN-002
    val bookId: Long,
    val barcode: String,
    val acquisitionDate: Long,
    val acquisitionPrice: Double,
    val currentLocation: String,
    val status: BookStatus = BookStatus.AVAILABLE,
    val condition: String = "Good",
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
)

enum class BookStatus {
    AVAILABLE, BORROWED, RESERVED, DAMAGED, LOST, UNDER_MAINTENANCE
}

@Entity(tableName = "authors")
data class Author(
    @PrimaryKey(autoGenerate = true)
    val authorId: Long = 0,
    val name: String,
    val biography: String? = null,
    val nationality: String? = null,
    val birthDate: Long? = null,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
)

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true)
    val categoryId: Long = 0,
    val name: String,
    val description: String? = null,
    val parentCategoryId: Long? = null,
    val path: String = "", // Untuk pencarian rekursif
    val level: Int = 0,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null
)

// Tabel penghubung many-to-many
@Entity(
    tableName = "book_author_cross_ref",
    primaryKeys = ["bookId", "authorId"]
)
data class BookAuthorCrossRef(
    val bookId: Long,
    val authorId: Long
)

@Entity(
    tableName = "book_category_cross_ref",
    primaryKeys = ["bookId", "categoryId"]
)
data class BookCategoryCrossRef(
    val bookId: Long,
    val categoryId: Long
)

// Audit Log untuk tracking perubahan
@Entity(tableName = "audit_logs")
data class AuditLog(
    @PrimaryKey(autoGenerate = true)
    val auditId: Long = 0,
    val tableName: String,
    val recordId: Long,
    val action: AuditAction,
    val oldValue: String?,
    val newValue: String?,
    val userId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val ipAddress: String? = null
)

enum class AuditAction {
    INSERT, UPDATE, DELETE, SOFT_DELETE, RESTORE
}

@Entity(tableName = "borrow_records")
data class BorrowRecord(
    @PrimaryKey(autoGenerate = true)
    val recordId: Long = 0,
    val copyId: String,
    val borrowerId: String,
    val borrowDate: Long,
    val dueDate: Long,
    val returnDate: Long? = null,
    val status: BorrowStatus = BorrowStatus.BORROWED,
    val fineAmount: Double = 0.0
)

enum class BorrowStatus {
    BORROWED, RETURNED, OVERDUE, LOST
}