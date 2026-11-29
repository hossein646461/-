package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM ledger_accounts ORDER BY code ASC")
    fun observeAll(): Flow<List<LedgerAccountEntity>>

    @Query("SELECT * FROM ledger_accounts ORDER BY code ASC")
    suspend fun getAll(): List<LedgerAccountEntity>

    @Query("SELECT * FROM ledger_accounts WHERE code = :code LIMIT 1")
    suspend fun getByCode(code: String): LedgerAccountEntity?

    @Query("SELECT * FROM ledger_accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LedgerAccountEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(accounts: List<LedgerAccountEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: LedgerAccountEntity): Long

    @Update
    suspend fun update(account: LedgerAccountEntity)

    @Query("DELETE FROM ledger_accounts")
    suspend fun deleteAll()
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties ORDER BY name ASC")
    fun observeAll(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties ORDER BY name ASC")
    suspend fun getAll(): List<PartyEntity>

    @Query("SELECT * FROM parties WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(party: PartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(parties: List<PartyEntity>)

    @Update
    suspend fun update(party: PartyEntity)

    @Query("DELETE FROM parties WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM parties")
    suspend fun deleteAll()
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries ORDER BY dateMillis DESC, docNumber DESC")
    fun observeEntries(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_lines ORDER BY id ASC")
    fun observeLines(): Flow<List<JournalLineEntity>>

    @Query("SELECT * FROM journal_entries ORDER BY dateMillis DESC, docNumber DESC")
    suspend fun getAllEntries(): List<JournalEntryEntity>

    @Query("SELECT * FROM journal_lines ORDER BY id ASC")
    suspend fun getAllLines(): List<JournalLineEntity>

    @Query("SELECT COALESCE(MAX(docNumber), 1000) FROM journal_entries")
    suspend fun getMaxDocNumber(): Long

    @Query("SELECT COUNT(*) FROM journal_entries WHERE referenceHash = :hash AND createdAt >= :sinceMillis")
    suspend fun countRecentByHash(hash: String, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: JournalEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLines(lines: List<JournalLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntriesRaw(entries: List<JournalEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinesRaw(lines: List<JournalLineEntity>)

    @Transaction
    suspend fun insertBalancedEntry(entry: JournalEntryEntity, lines: List<JournalLineEntity>): Long {
        require(lines.size >= 2) { "سند حسابداری باید حداقل دو ردیف بدهکار و بستانکار داشته باشد." }
        var totalDebit = 0L
        var totalCredit = 0L
        for (line in lines) {
            require(line.debitToman >= 0L && line.creditToman >= 0L) { "مبلغ منفی در ردیف سند مجاز نیست." }
            require(line.debitToman > 0L || line.creditToman > 0L) { "ردیف سند نمی‌تواند صفر باشد." }
            totalDebit += line.debitToman
            totalCredit += line.creditToman
        }
        require(totalDebit == totalCredit && totalDebit > 0L) {
            "عدم توازن سند: جمع بدهکار ($totalDebit) با جمع بستانکار ($totalCredit) برابر نیست."
        }
        val entryId = insertEntry(entry)
        val boundLines = lines.map { it.copy(entryId = entryId) }
        insertLines(boundLines)
        return entryId
    }

    @Query("DELETE FROM journal_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("DELETE FROM journal_lines")
    suspend fun deleteAllLines()

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAllEntries()
}

@Dao
interface ChequeDao {
    @Query("SELECT * FROM cheques ORDER BY dueDateMillis ASC")
    fun observeAll(): Flow<List<ChequeEntity>>

    @Query("SELECT * FROM cheques ORDER BY dueDateMillis ASC")
    suspend fun getAll(): List<ChequeEntity>

    @Query("SELECT * FROM cheques WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ChequeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cheque: ChequeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cheques: List<ChequeEntity>)

    @Update
    suspend fun update(cheque: ChequeEntity)

    @Query("DELETE FROM cheques WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cheques")
    suspend fun deleteAll()
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, id DESC")
    fun observeInvoices(): Flow<List<InvoiceEntity>>

    @Query("SELECT * FROM invoice_items ORDER BY id ASC")
    fun observeItems(): Flow<List<InvoiceItemEntity>>

    @Query("SELECT * FROM invoices ORDER BY dateMillis DESC, id DESC")
    suspend fun getAllInvoices(): List<InvoiceEntity>

    @Query("SELECT * FROM invoice_items ORDER BY id ASC")
    suspend fun getAllItems(): List<InvoiceItemEntity>

    @Query("SELECT COUNT(*) FROM invoices")
    suspend fun countInvoices(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: InvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<InvoiceItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoicesRaw(invoices: List<InvoiceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItemsRaw(items: List<InvoiceItemEntity>)

    @Query("DELETE FROM invoices WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM invoice_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM invoices")
    suspend fun deleteAllInvoices()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun deleteAll()
}
