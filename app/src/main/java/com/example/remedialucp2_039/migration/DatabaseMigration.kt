package com.example.remedialucp2_039.migration

class DatabaseMigration {

    suspend fun migrateOldData(
        oldDatabase: OldBookDatabase,
        newDatabase: BookDatabase,
        scope: CoroutineScope
    ) {
        // Use container for batch processing
        val container = DataMigrationContainer(scope)

        container.migrateData(
            source = { oldDatabase.getAllBooks() },
            destination = { books ->
                newDatabase.withTransaction {
                    books.forEach { oldBook ->
                        val newBook = convertBook(oldBook)
                        newDatabase.bookDao().insert(newBook)
                    }
                }
            },
            batchSize = 1000 // Process 1000 records at a time
        )
    }

    private fun convertBook(oldBook: OldBook): Book {
        return Book(
            title = oldBook.title,
            isbn = oldBook.isbn,
            publisher = oldBook.publisher,
            publicationYear = oldBook.year,
            description = oldBook.description ?: ""
        )
    }
}

class DataMigrationContainer(
    private val scope: CoroutineScope
) {

    suspend fun <T> migrateData(
        source: suspend () -> List<T>,
        destination: suspend (List<T>) -> Unit,
        batchSize: Int = 500,
        onProgress: (Int) -> Unit = {}
    ) {
        withContext(Dispatchers.IO) {
            val allData = source()
            val totalBatches = ceil(allData.size.toDouble() / batchSize).toInt()

            (0 until totalBatches).forEach { batchIndex ->
                val start = batchIndex * batchSize
                val end = min(start + batchSize, allData.size)
                val batch = allData.subList(start, end)

                destination(batch)

                onProgress((batchIndex + 1) * 100 / totalBatches)

                // Yield to keep UI responsive
                delay(10)
            }
        }
    }
}