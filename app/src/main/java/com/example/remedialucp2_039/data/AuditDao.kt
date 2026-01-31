package com.example.remedialucp2_039.data
// BookRepository.kt
class BookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val categoryDao: CategoryDao,
    private val auditDao: AuditDao,
    private val database: BookDatabase, // Digunakan untuk withTransaction
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    // 1. Aturan Pencarian Agregat Rekursif
    suspend fun searchBooksRecursive(categoryId: Long): Flow<List<Book>> {
        return flow {
            val books = categoryDao.getBooksInCategoryRecursive(categoryId)
            emit(books.filter { !it.isDeleted })
        }.flowOn(dispatcher)
    }

    // 2. Aturan Transaksi & Rollback pada Penghapusan
    suspend fun deleteCategorySafely(
        categoryId: Long,
        isDeleteBooks: Boolean,
        userId: String
    ): Result<Unit> = withContext(dispatcher) {
        try {
            database.withTransaction {
                // Ambil semua buku di kategori tersebut (Rekursif)
                val books = categoryDao.getBooksInCategoryRecursive(categoryId)

                // Aturan: Cek apakah ada buku yang sedang dipinjam
                val hasBorrowed = books.any { bookDao.getBorrowedCopiesCount(it.bookId) > 0 }
                if (hasBorrowed) {
                    // Memicu ROLLBACK otomatis karena melempar Exception
                    throw IllegalStateException("Gagal: Kategori memiliki buku yang sedang dipinjam!")
                }

                if (isDeleteBooks) {
                    // Opsi A: Ikut dihapus secara logis (Soft Delete)
                    books.forEach { book ->
                        bookDao.softDelete(book.bookId, System.currentTimeMillis())
                    }
                } else {
                    // Opsi B: Dialihkan menjadi "Tanpa Kategori" (Uncategorized)
                    val uncategorizedId = 1L // ID Default kategori "Uncategorized"
                    books.forEach { book ->
                        // Hapus relasi lama, buat relasi baru ke Uncategorized
                        // (Gunakan CrossRefDao terkait)
                    }
                }

                // Soft Delete Kategori
                categoryDao.softDelete(categoryId, System.currentTimeMillis())

                // Aturan: Simpan Audit Log (Before/After)
                auditDao.insertLog(AuditLog(
                    tableName = "categories",
                    recordId = categoryId,
                    action = AuditAction.SOFT_DELETE,
                    oldValue = "CategoryID: $categoryId", // Simpan status sebelum
                    newValue = "isDeleted: 1", // Simpan status sesudah
                    userId = userId
                ))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}