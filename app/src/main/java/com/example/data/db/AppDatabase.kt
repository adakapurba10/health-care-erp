package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "medicines")
data class Medicine(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val manufacturer: String,
    val batch: String,
    val expiry: String,
    val purchaseRate: Double,
    val wholesaleRate: Double,
    val mrp: Double,
    val stockQty: Int,
    val gstRate: Double = 12.0,
    val barcode: String = "",
    val composition: String = "",
    val category: String = ""
)

@Serializable
@Entity(tableName = "retailers")
data class Retailer(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val gstin: String = "",
    val phone: String = "",
    val outstanding: Double = 0.0,
    val drugLicenseNo: String = "",
    val panNo: String = "",
    val address: String = "",
    val pincode: String = "",
    val contactPerson: String = "",
    val bcdaNo: String = "",
    val verificationStatus: String = "VERIFIED_AI", // UNVERIFIED, VERIFIED_AI, PORTAL_SYNCED
    val verifiedSource: String = "GST & DL PORTAL", // DRUG_LICENCE_PORTAL, GST_PORTAL, PAN_PORTAL
    val verificationDate: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Serializable
data class SaleInvoiceItem(
    val sr: Int = 1,
    val description: String,
    val hsn: String = "3004",
    val mfg: String = "",
    val qty: Int = 1,
    val freeQty: Int = 0,
    val unit: String = "10'S",
    val batch: String = "",
    val expDt: String = "",
    val mrp: Double = 0.0,
    val rate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val taxable: Double = 0.0,
    val cgstPercent: Double = 2.5,
    val sgstPercent: Double = 2.5,
    val amount: Double = 0.0
)

@Serializable
@Entity(tableName = "invoices")
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val invoiceNo: String = "",
    val retailerId: Int = 0,
    val retailerName: String,
    val customerAddress: String = "",
    val customerPhone: String = "",
    val customerGstin: String = "",
    val customerBcdaNo: String = "",
    val date: Long = System.currentTimeMillis(),
    val totalAmount: Double,
    val totalGst: Double = 0.0,
    val grossAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val roundOff: Double = 0.0,
    val paymentMode: String = "CASH",
    val status: String = "Paid", // e.g., "Paid", "Due", "Delivered & Signed"
    val itemsJson: String = "",
    val signatureBlob: ByteArray? = null,
    val receivedByName: String = "",
    val deliveredAt: Long = 0L,
    val deliveryCharge: Double = 0.0,
    val deliveryPerson: String = "",
    val billedBy: String = ""
)

@Serializable
@Entity(tableName = "staff_members")
data class StaffMember(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val staffCode: String = "",
    val name: String,
    val phone: String = "",
    val role: String = "STAFF", // "ADMIN", "PHARMACIST", "BILLING_CASHIER", "DELIVERY_EXECUTIVE", "STAFF"
    val pin: String = "1234",
    val monthlySalary: Double = 15000.0,
    val dailyWage: Double = 500.0,
    val salaryType: String = "MONTHLY", // "MONTHLY", "DAILY"
    val joinDate: Long = System.currentTimeMillis(),
    val active: Boolean = true,
    val workingDaysThisMonth: Int = 26,
    val incentivePercent: Double = 0.5,
    val address: String = ""
)

@Serializable
@Entity(tableName = "salary_payments")
data class SalaryPayment(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val staffId: Int = 0,
    val staffName: String = "",
    val monthYear: String = "", // e.g. "08/2026"
    val baseAmount: Double = 0.0,
    val bonusIncentive: Double = 0.0,
    val deductions: Double = 0.0,
    val netPaidAmount: Double = 0.0,
    val paymentDate: Long = System.currentTimeMillis(),
    val paymentMode: String = "CASH", // "CASH", "UPI", "BANK_TRANSFER"
    val remarks: String = "",
    val status: String = "PAID"
)

@Serializable
@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String,
    val gstin: String = "",
    val outstanding: Double = 0.0,
    // Supplier Relationship Management (CRM) Fields
    val companyName: String = "",
    val email: String = "",
    val contactPerson: String = "",
    val contactPersonPhone: String = "",
    val drugLicenseNo: String = "",
    val address: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankIfsc: String = "",
    val upiId: String = "",
    val preferredPaymentMethod: String = "NEFT/RTGS", // NEFT/RTGS, UPI, Cheque, Cash
    val creditLimit: Double = 150000.0,
    val creditDays: Int = 30, // 15, 30, 45, 60 days
    val cashDiscountPercent: Double = 0.0,
    val paymentTerms: String = "Net 30 Days",
    val rating: Double = 5.0,
    val notes: String = "",
    val status: String = "Active", // Active, On Hold, Review
    val lastPaymentDate: Long = 0L,
    val lastPaymentAmount: Double = 0.0,
    val lastReminderSentDate: Long = 0L,
    val reminderCount: Int = 0
)

@Serializable
data class PurchaseItem(
    val medicineId: Int = 0,
    val name: String,
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val qty: Int = 1,
    val purchaseRate: Double = 0.0,
    val mrp: Double = 0.0,
    val gstRate: Double = 5.0,
    val hsn: String = "3004"
)

@Serializable
@Entity(tableName = "purchase_invoices")
data class PurchaseInvoice(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val purchaseBillNo: String,
    val supplierId: Int = 0,
    val supplierName: String,
    val supplierGstin: String = "",
    val supplierPhone: String = "",
    val date: Long = System.currentTimeMillis(),
    val totalAmount: Double = 0.0,
    val totalGst: Double = 0.0,
    val itemsJson: String = "",
    val status: String = "Received" // "Received", "Returned", "Partially Returned"
)

@Serializable
data class PurchaseReturnItem(
    val medicineId: Int = 0,
    val name: String,
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val returnQty: Int = 1,
    val purchasedQty: Int = 1,
    val rate: Double = 0.0,
    val gstRate: Double = 5.0,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val totalCreditAmount: Double = 0.0,
    val reason: String = "Expired Stock"
)

@Serializable
@Entity(tableName = "purchase_returns")
data class PurchaseReturn(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val creditNoteNo: String, // e.g. "CN-2026-001"
    val originalPurchaseBillNo: String,
    val originalPurchaseDate: Long,
    val supplierId: Int = 0,
    val supplierName: String,
    val supplierGstin: String = "",
    val supplierPhone: String = "",
    val date: Long = System.currentTimeMillis(),
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotalCredit: Double = 0.0,
    val reason: String = "Purchase Return / Expiry & Damage",
    val itemsJson: String = "",
    val status: String = "Processed"
)

@Serializable
data class NoteItem(
    val medicineId: Int = 0,
    val name: String,
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val qty: Int = 1,
    val originalQty: Int = 1,
    val rate: Double = 0.0,
    val gstRate: Double = 5.0,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val reason: String = ""
)

@Serializable
@Entity(tableName = "credit_debit_notes")
data class CreditDebitNote(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val noteNo: String, // e.g. "PCN-2026-001", "PDN-2026-001", "SCN-2026-001", "SDN-2026-001"
    val noteType: String, // "PURCHASE_CREDIT_NOTE", "PURCHASE_DEBIT_NOTE", "SALE_CREDIT_NOTE", "SALE_DEBIT_NOTE"
    val partyType: String = "SUPPLIER", // "SUPPLIER" or "RETAILER"
    val partyId: Int = 0,
    val partyName: String,
    val partyGstin: String = "",
    val partyPhone: String = "",
    val partyAddress: String = "",
    val originalBillNo: String, // Purchase Bill No or Sale Invoice No
    val originalBillDate: Long, // Purchase Bill Date or Sale Invoice Date
    val date: Long = System.currentTimeMillis(),
    val daysSinceBillDate: Int = 0,
    val isWithin7Days: Boolean = true,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotal: Double = 0.0,
    val reason: String = "",
    val itemsJson: String = "",
    val status: String = "Processed" // Processed, Settled
)

@Serializable
@Entity(tableName = "transactions")
data class LedgerTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // "Purchase", "Sale", "Payment In", "Payment Out"
    val referenceId: Int, // Retailer ID or Supplier ID
    val referenceName: String, // Retailer Name or Supplier Name
    val date: Long = System.currentTimeMillis(),
    val amount: Double
)

@Serializable
data class DatabaseBackup(
    val medicines: List<Medicine>,
    val retailers: List<Retailer>,
    val invoices: List<Invoice>,
    val suppliers: List<Supplier>,
    val transactions: List<LedgerTransaction>
)

@Dao
interface AppDao {
    @Query("SELECT * FROM medicines ORDER BY name ASC")
    fun getAllMedicines(): Flow<List<Medicine>>

    @Query("SELECT * FROM medicines")
    suspend fun getAllMedicinesSync(): List<Medicine>

    @Query("SELECT * FROM medicines WHERE stockQty < :threshold ORDER BY name ASC")
    fun getLowStockMedicines(threshold: Int): Flow<List<Medicine>>

    @Query("SELECT * FROM medicines WHERE barcode = :barcode LIMIT 1")
    suspend fun getMedicineByBarcode(barcode: String): Medicine?

    @Query("SELECT * FROM medicines WHERE id = :id LIMIT 1")
    suspend fun getMedicineById(id: Int): Medicine?

    @Query("SELECT * FROM medicines WHERE (barcode = :code AND :code != '') OR name LIKE '%' || :query || '%' LIMIT 1")
    suspend fun findMedicineByBarcodeOrName(code: String, query: String): Medicine?

    @Query("SELECT * FROM medicines WHERE barcode LIKE '%' || :query || '%' OR name LIKE '%' || :query || '%' OR composition LIKE '%' || :query || '%'")
    fun searchMedicinesWithBarcode(query: String): Flow<List<Medicine>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicine(medicine: Medicine)

    @Query("UPDATE medicines SET stockQty = MAX(0, stockQty - :qty) WHERE name = :name OR (batch = :batch AND :batch != '')")
    suspend fun deductStock(name: String, batch: String, qty: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedicines(medicines: List<Medicine>)

    @Query("DELETE FROM medicines")
    suspend fun wipeMedicines()

    @Query("SELECT * FROM retailers ORDER BY name ASC")
    fun getAllRetailers(): Flow<List<Retailer>>

    @Query("SELECT * FROM retailers")
    suspend fun getAllRetailersSync(): List<Retailer>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRetailer(retailer: Retailer)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRetailers(retailers: List<Retailer>)

    @Query("DELETE FROM retailers")
    suspend fun wipeRetailers()

    @Query("SELECT * FROM invoices ORDER BY date DESC")
    fun getAllInvoices(): Flow<List<Invoice>>

    @Query("SELECT * FROM invoices")
    suspend fun getAllInvoicesSync(): List<Invoice>

    @Query("SELECT * FROM invoices WHERE id = :id LIMIT 1")
    suspend fun getInvoiceById(id: Int): Invoice?

    @Query("SELECT * FROM invoices WHERE invoiceNo = :invoiceNo LIMIT 1")
    suspend fun getInvoiceByNo(invoiceNo: String): Invoice?

    @Query("UPDATE invoices SET signatureBlob = :signatureBlob, receivedByName = :receivedByName, deliveredAt = :deliveredAt, status = 'Delivered & Signed' WHERE id = :invoiceId OR invoiceNo = :invoiceNo")
    suspend fun updateDeliverySignature(invoiceId: Int, invoiceNo: String, signatureBlob: ByteArray, receivedByName: String, deliveredAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: Invoice)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoices(invoices: List<Invoice>)

    @Query("DELETE FROM invoices")
    suspend fun wipeInvoices()

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun getAllSuppliers(): Flow<List<Supplier>>

    @Query("SELECT * FROM suppliers")
    suspend fun getAllSuppliersSync(): List<Supplier>

    @Query("SELECT * FROM suppliers WHERE id = :id LIMIT 1")
    suspend fun getSupplierById(id: Int): Supplier?

    @Query("SELECT * FROM suppliers WHERE name = :name LIMIT 1")
    suspend fun getSupplierByName(name: String): Supplier?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplier(supplier: Supplier)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSuppliers(suppliers: List<Supplier>)

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplierById(id: Int)

    @Query("DELETE FROM suppliers")
    suspend fun wipeSuppliers()

    @Query("UPDATE suppliers SET lastReminderSentDate = :timestamp, reminderCount = reminderCount + 1 WHERE id = :id")
    suspend fun updateSupplierReminder(id: Int, timestamp: Long)

    @Query("UPDATE suppliers SET lastPaymentDate = :paymentDate, lastPaymentAmount = :paymentAmount, outstanding = MAX(0.0, outstanding - :paymentAmount) WHERE id = :id")
    suspend fun recordSupplierSettlement(id: Int, paymentAmount: Double, paymentDate: Long)

    @Query("UPDATE suppliers SET creditLimit = :creditLimit, creditDays = :creditDays, paymentTerms = :paymentTerms, cashDiscountPercent = :cashDiscount WHERE id = :id")
    suspend fun updateSupplierCreditAgreement(id: Int, creditLimit: Double, creditDays: Int, paymentTerms: String, cashDiscount: Double)

    @Query("SELECT SUM(outstanding) FROM suppliers")
    fun getTotalSupplierPayable(): Flow<Double?>

    @Query("SELECT SUM(creditLimit) FROM suppliers")
    fun getTotalSupplierCreditLimit(): Flow<Double?>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<LedgerTransaction>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsSync(): List<LedgerTransaction>

    @Query("SELECT * FROM transactions WHERE referenceId = :refId AND (type = 'Sale' OR type = 'Payment In') ORDER BY date DESC")
    fun getRetailerTransactions(refId: Int): Flow<List<LedgerTransaction>>

    @Query("SELECT * FROM transactions WHERE referenceId = :refId AND (type = 'Purchase' OR type = 'Payment Out') ORDER BY date DESC")
    fun getSupplierTransactions(refId: Int): Flow<List<LedgerTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: LedgerTransaction)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<LedgerTransaction>)

    @Query("DELETE FROM transactions")
    suspend fun wipeTransactions()

    @Transaction
    suspend fun restoreDatabase(backup: DatabaseBackup) {
        wipeMedicines()
        wipeRetailers()
        wipeInvoices()
        wipeSuppliers()
        wipeTransactions()
        
        insertMedicines(backup.medicines)
        insertRetailers(backup.retailers)
        insertInvoices(backup.invoices)
        insertSuppliers(backup.suppliers)
        insertTransactions(backup.transactions)
    }

    @Query("UPDATE retailers SET outstanding = outstanding + :amountChange WHERE id = :id")
    suspend fun updateRetailerOutstanding(id: Int, amountChange: Double)

    @Query("UPDATE suppliers SET outstanding = outstanding + :amountChange WHERE id = :id")
    suspend fun updateSupplierOutstanding(id: Int, amountChange: Double)
    
    @Query("SELECT * FROM purchase_invoices ORDER BY date DESC")
    fun getAllPurchaseInvoices(): Flow<List<PurchaseInvoice>>

    @Query("SELECT * FROM purchase_invoices")
    suspend fun getAllPurchaseInvoicesSync(): List<PurchaseInvoice>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id LIMIT 1")
    suspend fun getPurchaseInvoiceById(id: Int): PurchaseInvoice?

    @Query("SELECT * FROM purchase_invoices WHERE purchaseBillNo = :billNo LIMIT 1")
    suspend fun getPurchaseInvoiceByBillNo(billNo: String): PurchaseInvoice?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseInvoice(invoice: PurchaseInvoice)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseInvoices(invoices: List<PurchaseInvoice>)

    @Query("UPDATE purchase_invoices SET status = :status WHERE id = :id OR purchaseBillNo = :billNo")
    suspend fun updatePurchaseInvoiceStatus(id: Int, billNo: String, status: String)

    @Query("DELETE FROM purchase_invoices")
    suspend fun wipePurchaseInvoices()

    @Query("SELECT * FROM purchase_returns ORDER BY date DESC")
    fun getAllPurchaseReturns(): Flow<List<PurchaseReturn>>

    @Query("SELECT * FROM purchase_returns")
    suspend fun getAllPurchaseReturnsSync(): List<PurchaseReturn>

    @Query("SELECT * FROM purchase_returns WHERE id = :id LIMIT 1")
    suspend fun getPurchaseReturnById(id: Int): PurchaseReturn?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseReturn(purchaseReturn: PurchaseReturn)

    @Query("DELETE FROM purchase_returns")
    suspend fun wipePurchaseReturns()

    @Query("SELECT * FROM credit_debit_notes ORDER BY date DESC")
    fun getAllCreditDebitNotes(): Flow<List<CreditDebitNote>>

    @Query("SELECT * FROM credit_debit_notes")
    suspend fun getAllCreditDebitNotesSync(): List<CreditDebitNote>

    @Query("SELECT * FROM credit_debit_notes WHERE noteType = :type ORDER BY date DESC")
    fun getCreditDebitNotesByType(type: String): Flow<List<CreditDebitNote>>

    @Query("SELECT * FROM credit_debit_notes WHERE id = :id LIMIT 1")
    suspend fun getCreditDebitNoteById(id: Int): CreditDebitNote?

    @Query("SELECT * FROM credit_debit_notes WHERE noteNo = :noteNo LIMIT 1")
    suspend fun getCreditDebitNoteByNo(noteNo: String): CreditDebitNote?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreditDebitNote(note: CreditDebitNote)

    @Query("DELETE FROM credit_debit_notes WHERE id = :id")
    suspend fun deleteCreditDebitNoteById(id: Int)

    @Query("DELETE FROM credit_debit_notes")
    suspend fun wipeCreditDebitNotes()

    @Query("UPDATE medicines SET stockQty = stockQty + :qty WHERE name = :name OR (batch = :batch AND :batch != '')")
    suspend fun restoreStock(name: String, batch: String, qty: Int)

    @Query("SELECT SUM(grandTotalCredit) FROM purchase_returns")
    fun getTotalPurchaseReturns(): Flow<Double?>

    @Query("SELECT SUM(stockQty * purchaseRate) FROM medicines")
    fun getStockValue(): Flow<Double?>
    
    @Query("SELECT SUM(outstanding) FROM retailers")
    fun getTotalOutstanding(): Flow<Double?>
    
    @Query("SELECT SUM(totalAmount) FROM invoices")
    fun getTotalSales(): Flow<Double?>

    // Advance Party Order Book Queries
    @Query("SELECT * FROM party_orders ORDER BY orderDate DESC")
    fun getAllPartyOrders(): Flow<List<com.example.data.partyorder.PartyOrder>>

    @Query("SELECT * FROM party_orders ORDER BY orderDate DESC")
    suspend fun getAllPartyOrdersSync(): List<com.example.data.partyorder.PartyOrder>

    @Query("SELECT * FROM party_orders WHERE id = :id LIMIT 1")
    suspend fun getPartyOrderById(id: Int): com.example.data.partyorder.PartyOrder?

    @Query("SELECT * FROM party_orders WHERE orderNo = :orderNo LIMIT 1")
    suspend fun getPartyOrderByNo(orderNo: String): com.example.data.partyorder.PartyOrder?

    @Query("SELECT * FROM party_orders WHERE status = :status ORDER BY orderDate DESC")
    fun getPartyOrdersByStatus(status: String): Flow<List<com.example.data.partyorder.PartyOrder>>

    @Query("SELECT * FROM party_orders WHERE retailerId = :retailerId ORDER BY orderDate DESC")
    fun getPartyOrdersByRetailer(retailerId: Int): Flow<List<com.example.data.partyorder.PartyOrder>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPartyOrder(order: com.example.data.partyorder.PartyOrder): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPartyOrders(orders: List<com.example.data.partyorder.PartyOrder>)

    @Query("UPDATE party_orders SET status = :status, executedInvoiceNo = :executedInvoiceNo, executedAt = :executedAt WHERE id = :id")
    suspend fun updatePartyOrderStatus(id: Int, status: String, executedInvoiceNo: String = "", executedAt: Long = 0L)

    @Query("DELETE FROM party_orders WHERE id = :id")
    suspend fun deletePartyOrderById(id: Int)

    @Query("DELETE FROM party_orders")
    suspend fun wipePartyOrders()

    @Query("SELECT COUNT(*) FROM party_orders WHERE status != 'EXECUTED' AND status != 'CANCELLED'")
    fun getPendingPartyOrdersCount(): Flow<Int>

    // Staff & Payroll Management Queries
    @Query("SELECT * FROM staff_members ORDER BY name ASC")
    fun getAllStaffMembers(): Flow<List<StaffMember>>

    @Query("SELECT * FROM staff_members")
    suspend fun getAllStaffMembersSync(): List<StaffMember>

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getStaffMemberById(id: Int): StaffMember?

    @Query("SELECT * FROM staff_members WHERE staffCode = :code OR phone = :phone LIMIT 1")
    suspend fun getStaffMemberByCodeOrPhone(code: String, phone: String): StaffMember?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffMember(staff: StaffMember): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffMembers(staffList: List<StaffMember>)

    @Query("UPDATE staff_members SET workingDaysThisMonth = :days WHERE id = :id")
    suspend fun updateStaffAttendance(id: Int, days: Int)

    @Query("DELETE FROM staff_members WHERE id = :id")
    suspend fun deleteStaffMemberById(id: Int)

    @Query("DELETE FROM staff_members")
    suspend fun wipeStaffMembers()

    // Salary Payment Queries
    @Query("SELECT * FROM salary_payments ORDER BY paymentDate DESC")
    fun getAllSalaryPayments(): Flow<List<SalaryPayment>>

    @Query("SELECT * FROM salary_payments WHERE staffId = :staffId ORDER BY paymentDate DESC")
    fun getSalaryPaymentsByStaff(staffId: Int): Flow<List<SalaryPayment>>

    @Query("SELECT * FROM salary_payments WHERE monthYear = :monthYear ORDER BY paymentDate DESC")
    fun getSalaryPaymentsByMonth(monthYear: String): Flow<List<SalaryPayment>>

    @Query("SELECT SUM(netPaidAmount) FROM salary_payments WHERE monthYear = :monthYear")
    fun getTotalSalaryPaidForMonth(monthYear: String): Flow<Double?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalaryPayment(payment: SalaryPayment): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalaryPayments(payments: List<SalaryPayment>)

    @Query("DELETE FROM salary_payments WHERE id = :id")
    suspend fun deleteSalaryPaymentById(id: Int)

    @Query("DELETE FROM salary_payments")
    suspend fun wipeSalaryPayments()
}

@Database(
    entities = [
        Medicine::class,
        Retailer::class,
        Invoice::class,
        Supplier::class,
        LedgerTransaction::class,
        PurchaseInvoice::class,
        PurchaseReturn::class,
        CreditDebitNote::class,
        com.example.data.partyorder.PartyOrder::class,
        StaffMember::class,
        SalaryPayment::class
    ],
    version = 11,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appDao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "healthcare-db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
