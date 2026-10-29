package com.example.nonno.files

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.SqlExpressionBuilder.less
import org.jetbrains.exposed.sql.SqlExpressionBuilder.isNull
import org.jetbrains.exposed.sql.transactions.transaction

object ArchivoTable : Table("private_files") {
    val id = varchar("id", 36)
    val owner = varchar("owner_id", 128)
    val operation = varchar("operation_id", 128)
    val kind = varchar("kind", 16)
    val mime = varchar("mime", 64)
    val extension = varchar("extension", 8)
    val size = long("size_bytes")
    val sha256 = varchar("sha256", 64)
    val createdAt = long("created_at")
    val requestId = varchar("request_id", 128).nullable()
    override val primaryKey = PrimaryKey(id)
    init { uniqueIndex(owner, operation) }
}

class ExposedFileRepository(private val database: Database) : FileRepository {
    private suspend fun <T> db(block: Transaction.() -> T): T = withContext(Dispatchers.IO) { transaction(database, block) }
    private fun ResultRow.file() = PrivateFile(this[ArchivoTable.id], this[ArchivoTable.owner], this[ArchivoTable.operation],
        FileKind.valueOf(this[ArchivoTable.kind]), this[ArchivoTable.mime], this[ArchivoTable.extension], this[ArchivoTable.size],
        this[ArchivoTable.sha256], this[ArchivoTable.createdAt], this[ArchivoTable.requestId])
    override suspend fun byOperation(owner: String, operation: String) = db {
        ArchivoTable.selectAll().where { (ArchivoTable.owner eq owner) and (ArchivoTable.operation eq operation) }.singleOrNull()?.file()
    }
    override suspend fun byId(id: String) = db { ArchivoTable.selectAll().where { ArchivoTable.id eq id }.singleOrNull()?.file() }
    override suspend fun saveIfAbsent(file: PrivateFile) = db {
        ArchivoTable.insertIgnore {
            it[id] = file.id; it[owner] = file.owner; it[operation] = file.operation; it[kind] = file.kind.name
            it[mime] = file.mime; it[extension] = file.extension; it[size] = file.size; it[sha256] = file.sha256
            it[createdAt] = file.createdAt; it[requestId] = file.requestId
        }
        ArchivoTable.selectAll().where { (ArchivoTable.owner eq file.owner) and (ArchivoTable.operation eq file.operation) }.single().file()
    }
    override suspend fun link(id: String, owner: String, requestId: String) = db {
        ArchivoTable.update({ (ArchivoTable.id eq id) and (ArchivoTable.owner eq owner) and
            (ArchivoTable.requestId.isNull() or (ArchivoTable.requestId eq requestId)) }) { it[ArchivoTable.requestId] = requestId } == 1
    }
    override suspend fun removeUnlinkedBefore(before: Long) = db {
        val rows = ArchivoTable.selectAll().where { ArchivoTable.requestId.isNull() and (ArchivoTable.createdAt less before) }.forUpdate().map { it.file() }
        rows.forEach { file -> ArchivoTable.deleteWhere { (ArchivoTable.id eq file.id) and ArchivoTable.requestId.isNull() } }
        rows
    }
}
