package com.example.remedialucp2_039.data

@Dao
interface CategoryDao {

    @Insert
    suspend fun insert(category: Category): Long

    @Update
    suspend fun update(category: Category)

    @Query("UPDATE categories SET isDeleted = 1, deletedAt = :timestamp WHERE categoryId = :categoryId")
    suspend fun softDelete(categoryId: Long, timestamp: Long)

    @Transaction
    @Query("""
        WITH RECURSIVE category_tree AS (
            SELECT categoryId, name, parentCategoryId, path, level
            FROM categories 
            WHERE categoryId = :categoryId AND isDeleted = 0
            UNION ALL
            SELECT c.categoryId, c.name, c.parentCategoryId, c.path, c.level
            FROM categories c
            INNER JOIN category_tree ct ON c.parentCategoryId = ct.categoryId
            WHERE c.isDeleted = 0
        )
        SELECT * FROM category_tree
    """)
    suspend fun getSubcategoriesRecursive(categoryId: Long): List<Category>

    @Query("""
        WITH RECURSIVE category_tree AS (
            SELECT categoryId, name, parentCategoryId
            FROM categories 
            WHERE categoryId = :categoryId AND isDeleted = 0
            UNION ALL
            SELECT c.categoryId, c.name, c.parentCategoryId
            FROM categories c
            INNER JOIN category_tree ct ON c.parentCategoryId = ct.categoryId
            WHERE c.isDeleted = 0
        )
        SELECT b.* FROM books b
        INNER JOIN book_category_cross_ref bc ON b.bookId = bc.bookId
        WHERE bc.categoryId IN (SELECT categoryId FROM category_tree)
        AND b.isDeleted = 0
        ORDER BY b.title
    """)
    suspend fun getBooksInCategoryRecursive(categoryId: Long): List<Book>

    @Query("""
        SELECT * FROM categories 
        WHERE isDeleted = 0 
        ORDER BY level, name
    """)
    fun getAllCategoriesStream(): Flow<List<Category>>

    // Mencegah cyclic reference
    @Query("""
        WITH RECURSIVE path_check AS (
            SELECT parentCategoryId, 1 as depth
            FROM categories 
            WHERE categoryId = :parentId AND isDeleted = 0
            UNION ALL
            SELECT c.parentCategoryId, pc.depth + 1
            FROM categories c
            JOIN path_check pc ON c.categoryId = pc.parentCategoryId
            WHERE c.isDeleted = 0 AND pc.depth < 20
        )
        SELECT CASE 
            WHEN EXISTS(SELECT 1 FROM path_check WHERE parentCategoryId = :childId) 
            THEN 1 ELSE 0 
        END as hasCycle
    """)
    suspend fun checkForCycle(parentId: Long, childId: Long): Boolean
}