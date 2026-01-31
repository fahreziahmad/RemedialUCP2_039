package com.example.remedialucp2_039.data

@Dao
interface BookDao {

    @Insert
    suspend fun insert(book: Book): Long

    @Update
    suspend fun update(book: Book)

    @Query("UPDATE books SET isDeleted = 1, deletedAt = :timestamp WHERE bookId = :bookId")
    suspend fun softDelete(bookId: Long, timestamp: Long)

    @Transaction
    suspend fun deleteBookWithRelations(bookId: Long) {
        val timestamp = System.currentTimeMillis()

        try {
            beginTransaction()

            // Check if any copies are borrowed
            val borrowedCopies = getBorrowedCopiesCount(bookId)
            if (borrowedCopies > 0) {
                throw IllegalStateException("Cannot delete book with borrowed copies")
            }

            // Soft delete book
            softDelete(bookId, timestamp)

            // Soft delete all copies
            softDeleteCopies(bookId, timestamp)

            // Log the action
            // auditDao().logDelete(...) // Implement audit logging

            setTransactionSuccessful()
        } finally {
            endTransaction()
        }
    }

    @Query("""
        SELECT COUNT(*) FROM book_copies bc
        INNER JOIN borrow_records br ON bc.copyId = br.copyId
        WHERE bc.bookId = :bookId 
        AND br.status IN ('BORROWED', 'OVERDUE')
        AND bc.isDeleted = 0
    """)
    suspend fun getBorrowedCopiesCount(bookId: Long): Int

    @Query("UPDATE book_copies SET isDeleted = 1, deletedAt = :timestamp WHERE bookId = :bookId")
    suspend fun softDeleteCopies(bookId: Long, timestamp: Long)

    @Query("""
        SELECT b.*, 
               GROUP_CONCAT(a.name, ', ') as authors,
               c.name as mainCategory
        FROM books b
        LEFT JOIN book_author_cross_ref bac ON b.bookId = bac.bookId
        LEFT JOIN authors a ON bac.authorId = a.authorId
        LEFT JOIN book_category_cross_ref bcc ON b.bookId = bcc.bookId
        LEFT JOIN categories c ON bcc.categoryId = c.categoryId
        WHERE b.isDeleted = 0
        GROUP BY b.bookId
        ORDER BY b.title
    """)
    fun getAllBooksWithDetails(): Flow<List<BookWithDetails>>

    data class BookWithDetails(
        @Embedded val book: Book,
        val authors: String?,
        val mainCategory: String?
    )
}