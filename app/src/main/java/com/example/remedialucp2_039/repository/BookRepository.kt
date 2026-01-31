package com.example.remedialucp2_039.repository

class BookRepository @Inject constructor(
    private val bookDao: BookDao,
    private val categoryDao: CategoryDao,
    private val auditDao: AuditDao,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    suspend fun addBook(book: Book, authorIds: List<Long>, categoryIds: List<Long>): Result<Long> {
        return withContext(dispatcher) {
            try {
                // Validasi data
                validateBook(book)

                // Transaction untuk integritas data
                database.withTransaction {
                    val bookId = bookDao.insert(book)

                    // Insert hubungan many-to-many
                    authorIds.forEach { authorId ->
                        database.bookAuthorCrossRefDao()
                            .insert(BookAuthorCrossRef(bookId, authorId))
                    }

                    categoryIds.forEach { categoryId ->
                        database.bookCategoryCrossRefDao()
                            .insert(BookCategoryCrossRef(bookId, categoryId))
                    }

                    // Audit log
                    auditDao.logAction(
                        AuditLog(
                            tableName = "books",
                            recordId = bookId,
                            action = AuditAction.INSERT,
                            newValue = book.toJson(),
                            userId = getCurrentUserId()
                        )
                    )

                    Result.success(bookId)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun validateBook(book: Book) {
        val violations = mutableListOf<String>()

        if (book.title.isBlank()) {
            violations.add("Title cannot be empty")
        }

        if (book.isbn.isBlank() || !isValidISBN(book.isbn)) {
            violations.add("Invalid ISBN format")
        }

        if (book.publicationYear < 1800 || book.publicationYear > Calendar.getInstance().get(Calendar.YEAR)) {
            violations.add("Invalid publication year")
        }

        if (violations.isNotEmpty()) {
            throw ValidationException("Book validation failed", violations)
        }
    }

    private fun isValidISBN(isbn: String): Boolean {
        // Implement ISBN validation logic
        return isbn.matches(Regex("""\d{3}[-]?\d{1,5}[-]?\d{1,7}[-]?\d{1,7}[-]?\d"""))
    }

    @Transaction
    suspend fun deleteCategoryWithBooks(
        categoryId: Long,
        deleteBooks: Boolean = false
    ): Result<Unit> {
        return withContext(dispatcher) {
            try {
                database.withTransaction {
                    // Check for borrowed books in category
                    val books = categoryDao.getBooksInCategoryRecursive(categoryId)
                    val borrowedBooks = books.any { book ->
                        bookDao.getBorrowedCopiesCount(book.bookId) > 0
                    }

                    if (borrowedBooks) {
                        // Rollback transaction
                        throw IllegalStateException("Cannot delete category with borrowed books")
                    }

                    if (deleteBooks) {
                        // Soft delete all books in category
                        books.forEach { book ->
                            bookDao.deleteBookWithRelations(book.bookId)
                        }
                    } else {
                        // Move books to "Uncategorized"
                        val uncategorizedId = getOrCreateUncategorizedCategory()
                        books.forEach { book ->
                            // Update book-category relationship
                            database.bookCategoryCrossRefDao().apply {
                                deleteByBookIdAndCategoryId(book.bookId, categoryId)
                                insert(BookCategoryCrossRef(book.bookId, uncategorizedId))
                            }
                        }
                    }

                    // Soft delete category
                    categoryDao.softDelete(categoryId, System.currentTimeMillis())

                    // Audit log
                    auditDao.logAction(
                        AuditLog(
                            tableName = "categories",
                            recordId = categoryId,
                            action = AuditAction.SOFT_DELETE,
                            oldValue = categoryDao.getById(categoryId)?.toJson(),
                            userId = getCurrentUserId()
                        )
                    )

                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun searchBooksRecursive(categoryId: Long): Flow<List<Book>> {
        return categoryDao.getBooksInCategoryRecursive(categoryId)
            .map { books -> books.filter { !it.isDeleted } }
            .flowOn(dispatcher)
    }
}