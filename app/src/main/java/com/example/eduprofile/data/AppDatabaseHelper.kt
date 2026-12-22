package com.example.eduprofile.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Cơ sở dữ liệu SQLite cục bộ giúp toàn bộ ứng dụng Cassavas Lexicon
 * hoạt động 100% Offline (lưu tài khoản, từ vựng, SM-2, lịch sử tra cứu, Admin CMS).
 */
class AppDatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    /** Mô hình bản ghi người dùng lưu trong bảng `users`. */
    data class UserRecord(
        val id: Int,
        val fullname: String,
        val email: String,
        val password: String,
        val role: String,
        val level: String,
        val dailyGoal: Int,
        val wordCount: Int,
        val streakDays: Int,
        val streakRecord: Int,
        val xpTotal: Int,
        val todayReviewed: Int,
        val isBlocked: Boolean,
        val avatarPath: String = "",
        val coverPath: String = ""
    )

    /** Mô hình bản ghi từ vựng và thông số ôn tập SM-2 lưu trong bảng `words`. */
    data class WordRecord(
        val id: Int,
        val word: String,
        val phonetic: String,
        val pos: String,
        val cefr: String,
        val topic: String,
        val meaning: String,
        val exampleEn: String,
        val exampleVi: String,
        val example2En: String,
        val example2Vi: String,
        val mnemonic: String,
        val synonyms: List<String>,
        val antonyms: List<String>,
        val collocations: List<String>,
        val grammarNote: String,
        val languagePack: String,
        val status: String, // NEW, LEARNING, MASTERED
        val easeFactor: Float,
        val intervalDays: Int,
        val repetitions: Int,
        val isBookmarked: Boolean,
        val isInNotebook: Boolean,
        val approvalStatus: String, // APPROVED, PENDING, REJECTED
        val contributorEmail: String,
        val createdAt: Long = 0L,
        val reviewedAt: Long = 0L
    )

    /** Thống kê tiến độ học từ vựng theo tuần (phân bổ CEFR, từ loại và chỉ số SM-2). */
    data class WeeklyWordStats(
        val addedInWeek: Int,
        val masteredInWeek: Int,
        val notMasteredInWeek: Int,
        val totalNotebook: Int,
        val totalMastered: Int,
        val totalNotMastered: Int,
        val dueReviewCount: Int,
        val bookmarkedCount: Int,
        val avgEaseFactor: Float,
        val avgIntervalDays: Int,
        val cefrBreakdown: Map<String, Int>,
        val posBreakdown: Map<String, Int>
    )

    /** Mô hình gói từ vựng mẫu lưu trong bảng `study_packs`. */
    data class StudyPackRecord(
        val id: Int,
        val title: String,
        val isPublished: Boolean
    )

    /** Mô hình báo lỗi từ vựng từ người dùng lưu trong bảng `issue_reports`. */
    data class IssueRecord(
        val id: Int,
        val word: String,
        val description: String,
        val isResolved: Boolean
    )

    /**
     * Khởi tạo cấu trúc 5 bảng SQLite (`users`, `words`, `search_history`, `study_packs`, `issue_reports`)
     * và nạp dữ liệu mẫu ban đầu cho chế độ offline.
     */
    override fun onCreate(db: SQLiteDatabase) {
        // Tạo bảng users lưu thông tin tài khoản, vai trò, mục tiêu và tiến độ XP/Streak
        db.execSQL(
            """
            CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                fullname TEXT NOT NULL,
                email TEXT UNIQUE NOT NULL,
                password TEXT NOT NULL,
                role TEXT NOT NULL DEFAULT 'USER',
                level TEXT DEFAULT 'Trung cấp (B1 - B2)',
                daily_goal INTEGER DEFAULT 20,
                word_count INTEGER DEFAULT 8,
                streak_days INTEGER DEFAULT 18,
                streak_record INTEGER DEFAULT 24,
                xp_total INTEGER DEFAULT 1420,
                today_reviewed INTEGER DEFAULT 14,
                is_blocked INTEGER DEFAULT 0,
                avatar_path TEXT DEFAULT '',
                cover_path TEXT DEFAULT ''
            )
            """.trimIndent()
        )

        // Tạo bảng words lưu kho từ điển, sổ tay cá nhân, trạng thái duyệt và thông số SM-2
        db.execSQL(
            """
            CREATE TABLE words (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                word TEXT NOT NULL,
                phonetic TEXT DEFAULT '',
                pos TEXT DEFAULT 'Danh từ',
                cefr TEXT DEFAULT 'B2',
                topic TEXT DEFAULT 'IELTS Academic',
                meaning TEXT NOT NULL,
                example_en TEXT DEFAULT '',
                example_vi TEXT DEFAULT '',
                example2_en TEXT DEFAULT '',
                example2_vi TEXT DEFAULT '',
                mnemonic TEXT DEFAULT '',
                synonyms TEXT DEFAULT '',
                antonyms TEXT DEFAULT '',
                collocations TEXT DEFAULT '',
                grammar_note TEXT DEFAULT '',
                language_pack TEXT DEFAULT 'EN',
                status TEXT DEFAULT 'NEW',
                ease_factor REAL DEFAULT 2.5,
                interval_days INTEGER DEFAULT 1,
                repetitions INTEGER DEFAULT 0,
                is_bookmarked INTEGER DEFAULT 0,
                is_in_notebook INTEGER DEFAULT 1,
                approval_status TEXT DEFAULT 'APPROVED',
                contributor_email TEXT DEFAULT '',
                created_at INTEGER DEFAULT 0,
                reviewed_at INTEGER DEFAULT 0
            )
            """.trimIndent()
        )

        // Tạo bảng search_history lưu lịch sử tra cứu gần nhất (tránh trùng lặp theo query)
        db.execSQL(
            """
            CREATE TABLE search_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                query TEXT UNIQUE NOT NULL,
                searched_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        // Tạo bảng study_packs lưu danh sách gói học liệu phục vụ Admin CMS
        db.execSQL(
            """
            CREATE TABLE study_packs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                is_published INTEGER DEFAULT 1
            )
            """.trimIndent()
        )

        // Tạo bảng issue_reports lưu các phản hồi/báo lỗi từ vựng của học viên
        db.execSQL(
            """
            CREATE TABLE issue_reports (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                word TEXT NOT NULL,
                description TEXT NOT NULL,
                is_resolved INTEGER DEFAULT 0
            )
            """.trimIndent()
        )

        // Nạp dữ liệu mẫu mặc định ngay khi tạo database lần đầu
        seedInitialData(db)
    }

    /**
     * Nâng cấp schema SQLite an toàn qua từng phiên bản mà không làm mất dữ liệu hiện có.
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE users ADD COLUMN avatar_path TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
            try {
                db.execSQL("ALTER TABLE users ADD COLUMN cover_path TEXT NOT NULL DEFAULT ''")
            } catch (_: Exception) {}
        }
        if (oldVersion < 3) {
            try {
                db.execSQL("ALTER TABLE words ADD COLUMN reviewed_at INTEGER NOT NULL DEFAULT 0")
            } catch (_: Exception) {}
        }
        if (oldVersion < 5) {
            ensureDefaultUserAccount(db)
            return
        }
        recreateAllTables(db)
    }

    /**
     * Xử lý khi hạ phiên bản database bằng cách tạo lại toàn bộ bảng.
     */
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        recreateAllTables(db)
    }

    /** Xóa toàn bộ bảng cũ và khởi tạo lại schema cùng dữ liệu mẫu. */
    private fun recreateAllTables(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS users")
        db.execSQL("DROP TABLE IF EXISTS words")
        db.execSQL("DROP TABLE IF EXISTS search_history")
        db.execSQL("DROP TABLE IF EXISTS study_packs")
        db.execSQL("DROP TABLE IF EXISTS issue_reports")
        onCreate(db)
    }

    /** Đảm bảo các tài khoản mặc định (user / 123456, a / a) tồn tại khi nâng cấp DB từ phiên bản cũ. */
    private fun ensureDefaultUserAccount(db: SQLiteDatabase) {
        db.rawQuery("SELECT 1 FROM users WHERE LOWER(email) = 'user' LIMIT 1", null).use { c ->
            if (!c.moveToFirst()) {
                insertUserRaw(db, "Học Viên", "user", "123456", "USER", "Trung cấp (B1 - B2)", 20, 10, 1, 1, 100, 0, 0)
            }
        }
        db.rawQuery("SELECT 1 FROM users WHERE LOWER(email) = 'a' LIMIT 1", null).use { c ->
            if (!c.moveToFirst()) {
                insertUserRaw(db, "Tài khoản A", "a", "a", "USER", "Trung cấp (B1 - B2)", 20, 10, 1, 1, 100, 0, 0)
            }
        }
    }

    /**
     * Nạp dữ liệu khởi tạo ban đầu gồm tài khoản mẫu, từ vựng sổ tay, từ điển mở rộng,
     * lịch sử tìm kiếm, gói học và báo lỗi mẫu.
     */
    private fun seedInitialData(db: SQLiteDatabase) {
        // 1. Seed default users
        insertUserRaw(db, "Học Viên", "user", "123456", "USER", "Trung cấp (B1 - B2)", 20, 10, 1, 1, 100, 0, 0)
        insertUserRaw(db, "Tài khoản A", "a", "a", "USER", "Trung cấp (B1 - B2)", 20, 10, 1, 1, 100, 0, 0)
        insertUserRaw(db, "Văn Nguyễn Xuân Hòa", "xuanhoa.dev@tdc.edu.vn", "12345678", "USER", "Nâng cao (C1 - C2)", 20, 128, 18, 24, 1420, 14, 0)
        insertUserRaw(db, "Quản Trị Hệ Thống", "admin@cassavas.edu.vn", "12345678", "ADMIN", "Nâng cao (C1 - C2)", 30, 540, 45, 45, 5800, 20, 0)
        insertUserRaw(db, "Lê Hoàng Nguyên", "nguyen.le@tdc.edu.vn", "12345678", "USER", "Trung cấp (B1 - B2)", 15, 95, 12, 18, 980, 10, 0)
        insertUserRaw(db, "Khách Offline", OfflineSession.GUEST_EMAIL, "guest", "GUEST", "Trung cấp (B1 - B2)", 20, 10, 1, 1, 0, 0, 0)

        // 2. Seed rich offline dictionary & notebook words
        val now = System.currentTimeMillis()
        seedWord(
            db, "Serendipity", "/ˌser.ənˈdɪp.ə.ti/", "Danh từ", "C1", "IELTS Academic",
            "Sự tình cờ may mắn; khả năng phát hiện ra những điều thú vị, có giá trị một cách ngẫu nhiên.",
            "Finding this cozy café was pure serendipity.",
            "Việc tìm thấy quán cà phê ấm cúng này hoàn toàn là một sự tình cờ may mắn.",
            "Many scientific discoveries are a result of serendipity.",
            "Nhiều khám phá khoa học là kết quả của sự tình cờ may mắn.",
            "Mẹo nhớ: \"Se-ren-đi-pi-ty\" -> Đi dạo (đi) gặp chuyện vui bất ngờ.",
            "Chance,Fluke,Happy accident,Good luck",
            "Misfortune,Bad luck,Plan",
            "Pure serendipity (Hoàn toàn tình cờ)|A moment of serendipity (Khoảnh khắc kỳ diệu)",
            "Danh từ không đếm được (Uncountable noun). Thường đi kèm với tính từ \"pure\" hoặc \"happy\".",
            "EN", "LEARNING", 2.5f, 4, 2, 1, 1, "APPROVED", "system", now - 10000
        )
        seedWord(
            db, "Resilient", "/rɪˈzɪl.i.ənt/", "Tính từ", "B2", "Chuyên ngành IT",
            "Kiên cường, có khả năng phục hồi nhanh chóng sau khó khăn, biến cố hoặc thay đổi (trong IT: hệ thống chịu lỗi tốt).",
            "We need to build a resilient microservices architecture.",
            "Chúng ta cần xây dựng một kiến trúc microservices có khả năng chịu lỗi và phục hồi tốt.",
            "Children are often much more resilient than adults think.",
            "Trẻ em thường kiên cường hơn nhiều so với những gì người lớn nghĩ.",
            "Mẹo nhớ: \"Re\" (lại) + \"silient\" (bật dậy) -> Bị đẩy ngã vẫn bật dậy kiên cường.",
            "Tough,Flexible,Strong,Adaptable",
            "Fragile,Vulnerable,Weak",
            "Resilient system (Hệ thống chịu lỗi)|Emotionally resilient (Tinh thần kiên cường)",
            "Danh từ tương ứng là Resilience (/rɪˈzɪl.jəns/).",
            "EN", "MASTERED", 2.6f, 7, 3, 1, 1, "APPROVED", "system", now - 20000
        )
        seedWord(
            db, "Idempotent", "/ˌaɪ.dɛmˈpoʊ.tənt/", "Tính từ", "C2", "Chuyên ngành IT",
            "(Công nghệ thông tin / Toán) Lũy đẳng; tính chất của một thao tác mà dù thực hiện 1 lần hay nhiều lần đều cho ra cùng một kết quả mà không gây tác dụng phụ.",
            "HTTP GET, PUT, and DELETE methods should be idempotent.",
            "Các phương thức HTTP GET, PUT và DELETE cần đảm bảo tính lũy đẳng.",
            "An idempotent payment API prevents double charging.",
            "Một API thanh toán có tính idempotent giúp ngăn chặn việc trừ tiền hai lần.",
            "Mẹo nhớ: \"Idem\" (giống nhau) + \"potent\" (năng lực) -> Bao lần làm cũng y nguyên.",
            "Unchanging,Consistent,Repeatable",
            "Non-idempotent,Mutating",
            "Idempotent API|Idempotent operation|Idempotency key",
            "Danh từ là Idempotence hoặc Idempotency.",
            "EN", "LEARNING", 2.6f, 3, 2, 1, 1, "APPROVED", "system", now - 30000
        )
        seedWord(
            db, "Ephemeral", "/ɪˈfem.ər.əl/", "Tính từ", "C1", "IELTS Academic",
            "Phù du, chóng tàn, chỉ tồn tại hoặc kéo dài trong một thời gian rất ngắn ngủi.",
            "The ephemeral beauty of cherry blossoms lasts for just a few days each spring.",
            "Vẻ đẹp phù du của hoa anh đào chỉ kéo dài vài ngày ngắn ngủi mỗi độ xuân về.",
            "", "",
            "Mẹo nhớ: \"E-phe-me-ral\" -> Phù du như một giấc mơ thoáng qua.",
            "Fleeting,Transient,Short-lived,Temporary",
            "Permanent,Eternal,Enduring",
            "Ephemeral beauty|Ephemeral storage (Lưu trữ tạm thời)",
            "Thường dùng trong văn học hoặc hệ thống Cloud/Container.",
            "EN", "LEARNING", 2.4f, 1, 1, 0, 1, "APPROVED", "system", now - 40000
        )
        seedWord(
            db, "Pragmatic", "/præɡˈmæt.ɪk/", "Tính từ", "C1", "Giao tiếp hàng ngày",
            "Thực tế, thực dụng; giải quyết vấn đề dựa trên hiệu quả thực tế thay vì lý thuyết suông.",
            "We need a pragmatic approach to complete the product launch on time.",
            "Chúng ta cần một cách tiếp cận thực tế để hoàn thành việc ra mắt sản phẩm đúng hạn.",
            "", "",
            "Mẹo nhớ: \"Pragmatic\" -> Thực hành (practice) là trên hết, không lý thuyết suông.",
            "Practical,Realistic,Sensible",
            "Idealistic,Impractical,Unrealistic",
            "Pragmatic approach|Pragmatic programmer",
            "Trạng từ: Pragmatically.",
            "EN", "LEARNING", 2.5f, 2, 1, 0, 1, "APPROVED", "system", now - 50000
        )
        seedWord(
            db, "Ubiquitous", "/juːˈbɪk.wə.təs/", "Tính từ", "C1", "IELTS Academic",
            "Có mặt ở khắp mọi nơi, phổ biến rộng rãi khắp chốn.",
            "Smartphones have become ubiquitous in modern daily life.",
            "Điện thoại thông minh đã trở nên phổ biến ở khắp mọi nơi trong cuộc sống hiện đại.",
            "", "",
            "Mẹo nhớ: \"U-bi-qui-tous\" -> Đi đâu cũng gặp quen thuộc.",
            "Omnipresent,Everywhere,Pervasive,Universal",
            "Rare,Scarce",
            "Become ubiquitous|Ubiquitous computing (Điện toán mọi nơi)",
            "Danh từ: Ubiquity.",
            "EN", "NEW", 2.5f, 1, 0, 0, 1, "APPROVED", "system", now - 60000
        )
        seedWord(
            db, "Eloquent", "/ˈel.ə.kwənt/", "Tính từ", "B2", "Giao tiếp hàng ngày",
            "Hùng biện, lưu loát; có tài diễn đạt ý nghĩ và cảm xúc một cách thuyết phục và truyền cảm.",
            "Her eloquent speech inspired thousands of young engineers in the conference.",
            "Bài phát biểu hùng biện của cô đã truyền cảm hứng cho hàng ngàn kỹ sư trẻ trong hội nghị.",
            "", "",
            "Mẹo nhớ: \"E-loquent\" -> Lời nói lưu loát, truyền cảm.",
            "Articulate,Fluent,Expressive,Persuasive",
            "Inarticulate,Hesitant",
            "Eloquent speech|Eloquent speaker",
            "Danh từ: Eloquence.",
            "EN", "MASTERED", 2.6f, 7, 3, 0, 1, "APPROVED", "system", now - 70000
        )
        seedWord(
            db, "Tenacious", "/təˈneɪ.ʃəs/", "Tính từ", "C1", "IELTS Academic",
            "Bền bỉ, ngoan cường, kiên trì theo đuổi mục tiêu đến cùng mà không bao giờ bỏ cuộc.",
            "His tenacious investigation finally brought the truth to light after years.",
            "Cuộc điều tra kiên trì của anh cuối cùng đã đưa sự thật ra ánh sáng sau nhiều năm.",
            "", "",
            "Mẹo nhớ: \"Te-na-cious\" -> Bền bỉ bám chặt không buông.",
            "Persistent,Determined,Steadfast",
            "Irresolute,Weak",
            "Tenacious effort|Tenacious spirit",
            "Danh từ: Tenacity.",
            "EN", "NEW", 2.5f, 1, 0, 0, 1, "APPROVED", "system", now - 80000
        )
        seedWord(
            db, "Bite the bullet", "/baɪt ðə ˈbʊl.ɪt/", "Idiom", "C1", "Idioms & Phrasal",
            "Cắn răng chịu đựng; quyết tâm đối mặt với một tình huống khó khăn không thể tránh khỏi.",
            "I had to bite the bullet and refactor the entire legacy codebase.",
            "Tôi đành phải cắn răng quyết tâm viết lại toàn bộ đống code cũ kỹ đó.",
            "", "",
            "Hình ảnh cắn viên đạn khi đau -> Chấp nhận làm việc khó.",
            "Face the music,Grin and bear it",
            "Avoid,Chicken out",
            "Have to bite the bullet|Decide to bite the bullet",
            "Thành ngữ (Idiom). Nguồn gốc từ thời xưa khi binh lính cắn viên đạn chì lúc phẫu thuật.",
            "EN", "NEW", 2.5f, 1, 0, 0, 1, "APPROVED", "system", now - 90000
        )
        seedWord(
            db, "Articulate", "/ɑːˈtɪk.jə.lət/", "Động từ", "C1", "Giao tiếp hàng ngày",
            "Diễn đạt, bày tỏ ý tưởng hoặc cảm xúc một cách rõ ràng, mạch lạc, lưu loát.",
            "She struggled to articulate her thoughts during the interview.",
            "Cô ấy gặp khó khăn trong việc diễn đạt mạch lạc suy nghĩ của mình trong buổi phỏng vấn.",
            "", "",
            "Từ đắt giá cho CV: \"Ability to articulate complex technical concepts\".",
            "Express,Communicate,Eloquent,Fluent",
            "Mumble,Inarticulate,Hesitant",
            "Clearly articulate (Diễn đạt rõ ràng)|Articulate a vision (Trình bày tầm nhìn)",
            "Tính từ phát âm /ɑːˈtɪk.jə.lət/, Động từ phát âm đuôi /ɑːˈtɪk.jə.leɪt/.",
            "EN", "MASTERED", 2.6f, 6, 3, 0, 1, "APPROVED", "system", now - 100000
        )

        // Pending contributions for Admin CMS
        seedWord(
            db, "Concurrency", "/kənˈkʌr.ən.si/", "Danh từ", "C2", "Chuyên ngành IT",
            "Tính đồng thời; khả năng nhiều tác vụ tiến triển đan xen trong cùng khoảng thời gian.",
            "Kotlin coroutines simplify concurrency in Android apps.",
            "Kotlin coroutines giúp đơn giản hóa xử lý đồng thời trong ứng dụng Android.",
            "", "",
            "Con (cùng) + cur (chạy) -> Nhiều luồng cùng chạy.",
            "Parallelism,Multitasking",
            "Sequential",
            "Concurrency control|High concurrency",
            "Phân biệt với Parallelism (song song thực sự trên nhiều nhân CPU).",
            "EN", "NEW", 2.5f, 1, 0, 0, 0, "PENDING", "xuanhoa.dev@tdc.edu.vn", now - 110000
        )
        seedWord(
            db, "Zero-day", "/ˈzɪə.rəʊ deɪ/", "Danh từ", "C1", "Chuyên ngành IT",
            "Lỗ hổng bảo mật chưa được công bố hoặc chưa có bản vá từ nhà phát triển.",
            "Security teams patched the zero-day vulnerability immediately.",
            "Đội ngũ bảo mật đã vá ngay lập tức lỗ hổng zero-day.",
            "", "",
            "0 ngày chuẩn bị cho nhà phát triển -> Lỗ hổng mới toanh.",
            "Unpatched flaw",
            "Patched vulnerability",
            "Zero-day exploit|Zero-day vulnerability",
            "Thuật ngữ an toàn thông tin phổ biến.",
            "EN", "NEW", 2.5f, 1, 0, 0, 0, "PENDING", "nguyen.le@tdc.edu.vn", now - 120000
        )
        seedWord(
            db, "Synchronous", "/ˈsɪŋ.krə.nəs/", "Tính từ", "B2", "Chuyên ngành IT",
            "(Công nghệ) Đồng bộ; các tiến trình xảy ra theo trình tự chờ kết quả của nhau.",
            "Synchronous network calls can block the main UI thread.",
            "Các lệnh gọi mạng đồng bộ có thể làm nghẽn luồng giao diện chính.",
            "", "",
            "Syn (cùng) + chron (thời gian) -> Cùng nhịp thời gian.",
            "Sequential,Blocking",
            "Asynchronous",
            "Synchronous call|Synchronous execution",
            "Trái nghĩa: Asynchronous (Bất đồng bộ).",
            "EN", "NEW", 2.5f, 1, 0, 0, 0, "PENDING", "quang.tran@tdc.edu.vn", now - 130000
        )

        // Built-in offline dictionary expansion (available in Lookup immediately, optional save to notebook)
        val extraDictionary = listOf(
            arrayOf("Algorithm", "/ˈæl.ɡə.rɪ.ðəm/", "Danh từ", "B2", "Chuyên ngành IT", "Thuật toán; quy trình từng bước để giải quyết một bài toán.", "An efficient sorting algorithm runs fast.", "Thuật toán sắp xếp hiệu quả chạy rất nhanh.", "Từ điển Offline chuẩn"),
            arrayOf("Database", "/ˈdeɪ.tə.beɪs/", "Danh từ", "B1", "Chuyên ngành IT", "Cơ sở dữ liệu được tổ chức để lưu trữ và truy xuất.", "This app queries a local SQLite database.", "Ứng dụng này truy vấn cơ sở dữ liệu SQLite cục bộ.", "Thường dùng với SQLite, Room"),
            arrayOf("Implement", "/ˈɪm.plɪ.ment/", "Động từ", "B2", "Chuyên ngành IT", "Triển khai, thực thi một kế hoạch hoặc tính năng.", "We implemented offline search using SQLite.", "Chúng tôi đã triển khai tìm kiếm offline bằng SQLite.", "Danh từ: Implementation"),
            arrayOf("Optimize", "/ˈɒp.tɪ.maɪz/", "Động từ", "B2", "Chuyên ngành IT", "Tối ưu hóa hiệu năng, dung lượng hoặc quy trình.", "Optimize your code to save battery.", "Tối ưu mã nguồn để tiết kiệm pin.", "Danh từ: Optimization"),
            arrayOf("Collaborate", "/kəˈlæb.ə.reɪt/", "Động từ", "B2", "Giao tiếp", "Hợp tác, cùng làm việc để đạt mục tiêu chung.", "Developers collaborate smoothly on this branch.", "Các lập trình viên hợp tác nhịp nhàng trên nhánh này.", "Đi kèm giới từ 'with' / 'on'"),
            arrayOf("Ambiguous", "/æmˈbɪɡ.ju.əs/", "Tính từ", "C1", "IELTS Academic", "Mơ hồ, nhập nhằng, có thể hiểu theo nhiều nghĩa.", "Avoid ambiguous requirements in specs.", "Tránh các yêu cầu mơ hồ trong đặc tả.", "Trái nghĩa: Clear, Explicit"),
            arrayOf("Diligent", "/ˈdɪl.ɪ.dʒənt/", "Tính từ", "B2", "IELTS Academic", "Siêng năng, cần cù, tỉ mỉ trong công việc.", "A diligent learner reviews words daily.", "Người học chăm chỉ ôn từ vựng mỗi ngày.", "Đồng nghĩa: Hardworking"),
            arrayOf("Consistent", "/kənˈsɪs.tənt/", "Tính từ", "B2", "IELTS Academic", "Nhất quán, kiên định, ổn định theo thời gian.", "Consistent practice builds long-term memory.", "Luyện tập đều đặn giúp ghi nhớ dài lâu.", "Danh từ: Consistency"),
            arrayOf("Quickly", "/ˈkwɪk.li/", "Trạng từ", "A2", "Giao tiếp", "Một cách nhanh chóng, mau lẹ.", "Look up words quickly even without internet.", "Tra từ nhanh chóng ngay cả khi không có mạng.", "Tính từ gốc: Quick"),
            arrayOf("Frequently", "/ˈfriː.kwənt.li/", "Trạng từ", "B1", "Giao tiếp", "Thường xuyên, xảy ra nhiều lần.", "Review difficult flashcards frequently.", "Hãy ôn tập các thẻ khó thường xuyên.", "Đồng nghĩa: Often, Regularly"),
            arrayOf("Break a leg", "/breɪk ə leɡ/", "Idiom", "B2", "Idioms", "Chúc may mắn (thường dùng trước khi thi hoặc biểu diễn).", "Break a leg on your presentation tomorrow!", "Chúc bạn thuyết trình ngày mai thật suôn sẻ nhé!", "Thành ngữ tích cực"),
            arrayOf("Piece of cake", "/piːs əv keɪk/", "Idiom", "B1", "Idioms", "Dễ như ăn bánh; việc gì đó rất dễ làm.", "The offline vocabulary quiz was a piece of cake.", "Bài kiểm tra từ vựng offline dễ như ăn bánh.", "Thành ngữ giao tiếp thông dụng"),
            arrayOf("Cache", "/kæʃ/", "Danh từ", "B2", "Chuyên ngành IT", "Bộ nhớ đệm giúp truy xuất dữ liệu nhanh hơn.", "Offline cache makes startup instant.", "Bộ nhớ đệm offline giúp mở app tức thì.", "Phát âm giống 'cash'"),
            arrayOf("Deploy", "/dɪˈplɔɪ/", "Động từ", "B2", "Chuyên ngành IT", "Triển khai phát hành ứng dụng lên thiết bị hoặc máy chủ.", "Deploy the APK directly to your Android phone.", "Cài đặt file APK trực tiếp lên điện thoại Android.", "Danh từ: Deployment"),
            arrayOf("Refactor", "/ˌriːˈfæk.tər/", "Động từ", "C1", "Chuyên ngành IT", "Tái cấu trúc mã nguồn cho sạch hơn mà không đổi hành vi.", "Refactor UI binding into setControl and setEvent.", "Tái cấu trúc gắn view vào setControl và setEvent.", "Phổ biến trong Clean Code"),
            arrayOf("Persevere", "/ˌpɜː.sɪˈvɪər/", "Động từ", "C1", "IELTS Academic", "Kiên trì, bền bỉ vượt qua khó khăn.", "Persevere in learning 10 new words every evening.", "Kiên trì học 10 từ mới mỗi tối.", "Danh từ: Perseverance")
        )
        for ((idx, item) in extraDictionary.withIndex()) {
            seedWord(
                db,
                word = item[0], phonetic = item[1], pos = item[2], cefr = item[3],
                topic = item[4], meaning = item[5],
                exampleEn = item[6], exampleVi = item[7],
                example2En = "", example2Vi = "",
                mnemonic = item[8], synonyms = "", antonyms = "",
                collocations = "", grammarNote = "Từ vựng có sẵn Offline SQLite.",
                languagePack = "EN", status = "NEW", easeFactor = 2.5f,
                intervalDays = 1, repetitions = 0, isBookmarked = 0, isInNotebook = 0,
                approvalStatus = "APPROVED", contributorEmail = "system@tdc.edu.vn",
                createdAt = now - 140000 - (idx * 5000L)
            )
        }

        // 3. Seed Search History
        val recents = listOf("Serendipity", "Idempotent", "Ephemeral", "Pragmatic", "Ubiquitous", "Resilient")
        recents.forEachIndexed { idx, q ->
            val cv = ContentValues().apply {
                put("query", q)
                put("searched_at", now - idx * 1000L)
            }
            db.insert("search_history", null, cv)
        }

        // 4. Seed Study Packs
        listOf(
            "600 Từ Vựng TOEIC Cốt Lõi" to 1,
            "Tiếng Anh Chuyên Ngành CNTT" to 1,
            "Từ Vựng JLPT N3 - N2" to 0
        ).forEach { (title, pub) ->
            val cv = ContentValues().apply {
                put("title", title)
                put("is_published", pub)
            }
            db.insert("study_packs", null, cv)
        }

        // 5. Seed Issue Reports
        listOf(
            "Articulate" to "Cần bổ sung thêm phiên âm phân biệt giữa tính từ và động từ.",
            "Idempotent" to "Đề xuất thêm ví dụ minh họa về HTTP PUT/DELETE."
        ).forEach { (w, desc) ->
            val cv = ContentValues().apply {
                put("word", w)
                put("description", desc)
                put("is_resolved", 0)
            }
            db.insert("issue_reports", null, cv)
        }
    }

    /** Chèn trực tiếp một bản ghi người dùng mẫu vào bảng `users` khi seed/nâng cấp DB. */
    private fun insertUserRaw(
        db: SQLiteDatabase,
        fullname: String,
        email: String,
        password: String,
        role: String,
        level: String,
        dailyGoal: Int,
        wordCount: Int,
        streakDays: Int,
        streakRecord: Int,
        xpTotal: Int,
        todayReviewed: Int,
        isBlocked: Int
    ) {
        val cv = ContentValues().apply {
            put("fullname", fullname)
            put("email", email)
            put("password", password)
            put("role", role)
            put("level", level)
            put("daily_goal", dailyGoal)
            put("word_count", wordCount)
            put("streak_days", streakDays)
            put("streak_record", streakRecord)
            put("xp_total", xpTotal)
            put("today_reviewed", todayReviewed)
            put("is_blocked", isBlocked)
        }
        db.insert("users", null, cv)
    }

    /** Chèn trực tiếp một bản ghi từ vựng mẫu vào bảng `words` khi khởi tạo DB. */
    private fun seedWord(
        db: SQLiteDatabase,
        word: String,
        phonetic: String,
        pos: String,
        cefr: String,
        topic: String,
        meaning: String,
        exampleEn: String,
        exampleVi: String,
        example2En: String,
        example2Vi: String,
        mnemonic: String,
        synonyms: String,
        antonyms: String,
        collocations: String,
        grammarNote: String,
        languagePack: String,
        status: String,
        easeFactor: Float,
        intervalDays: Int,
        repetitions: Int,
        isBookmarked: Int,
        isInNotebook: Int,
        approvalStatus: String,
        contributorEmail: String,
        createdAt: Long
    ) {
        val cv = ContentValues().apply {
            put("word", word)
            put("phonetic", phonetic)
            put("pos", pos)
            put("cefr", cefr)
            put("topic", topic)
            put("meaning", meaning)
            put("example_en", exampleEn)
            put("example_vi", exampleVi)
            put("example2_en", example2En)
            put("example2_vi", example2Vi)
            put("mnemonic", mnemonic)
            put("synonyms", synonyms)
            put("antonyms", antonyms)
            put("collocations", collocations)
            put("grammar_note", grammarNote)
            put("language_pack", languagePack)
            put("status", status)
            put("ease_factor", easeFactor)
            put("interval_days", intervalDays)
            put("repetitions", repetitions)
            put("is_bookmarked", isBookmarked)
            put("is_in_notebook", isInNotebook)
            put("approval_status", approvalStatus)
            put("contributor_email", contributorEmail)
            put("created_at", createdAt)
        }
        db.insert("words", null, cv)
    }

    // ==================== USER OPERATIONS ====================

    /**
     * Xác thực đăng nhập offline bằng truy vấn tham số hóa trên bảng `users` (không phân biệt hoa/thường email).
     */
    fun authenticateUser(email: String, password: String): UserRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE LOWER(email) = LOWER(?) AND password = ? LIMIT 1",
            arrayOf(email.trim(), password)
        ).use { c ->
            if (c.moveToFirst()) return readUser(c)
        }
        return null
    }

    /**
     * Tìm kiếm thông tin người dùng theo [email] trong bảng `users` (truy vấn tham số hóa).
     */
    fun getUserByEmail(email: String): UserRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE LOWER(email) = LOWER(?) LIMIT 1",
            arrayOf(email.trim())
        ).use { c ->
            if (c.moveToFirst()) return readUser(c)
        }
        return null
    }

    /**
     * Lấy danh sách toàn bộ tài khoản người dùng (loại trừ tài khoản Khách Offline) cho màn hình quản trị.
     */
    fun getAllManagedUsers(): List<UserRecord> {
        val list = ArrayList<UserRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM users WHERE email != ? ORDER BY id ASC",
            arrayOf(OfflineSession.GUEST_EMAIL)
        ).use { c ->
            while (c.moveToNext()) list.add(readUser(c))
        }
        return list
    }

    /**
     * Đăng ký tài khoản học viên mới vào bảng `users`; trả về `false` nếu email đã tồn tại.
     */
    fun registerUser(
        fullname: String,
        email: String,
        password: String,
        level: String,
        dailyGoal: Int
    ): Boolean {
        if (getUserByEmail(email) != null) return false
        val cv = ContentValues().apply {
            put("fullname", fullname.trim())
            put("email", email.trim())
            put("password", password)
            put("role", "USER")
            put("level", level.ifEmpty { "Trung cấp (B1 - B2)" })
            put("daily_goal", dailyGoal)
            put("word_count", getNotebookWordCount())
            put("streak_days", 1)
            put("streak_record", 1)
            put("xp_total", 0)
            put("today_reviewed", 0)
            put("is_blocked", 0)
        }
        return writableDatabase.insert("users", null, cv) != -1L
    }

    /**
     * Đổi mật khẩu cho tài khoản [email] sau khi xác thực mật khẩu cũ [oldPassword].
     */
    fun updateUserPassword(email: String, oldPassword: String, newPassword: String): Boolean {
        val user = authenticateUser(email, oldPassword) ?: return false
        val cv = ContentValues().apply { put("password", newPassword) }
        return writableDatabase.update("users", cv, "id = ?", arrayOf(user.id.toString())) > 0
    }

    /**
     * Đặt lại mật khẩu trực tiếp trong chế độ offline cho tài khoản [email].
     */
    fun resetPasswordOffline(email: String, newPassword: String): Boolean {
        val user = getUserByEmail(email) ?: return false
        val cv = ContentValues().apply { put("password", newPassword) }
        return writableDatabase.update("users", cv, "id = ?", arrayOf(user.id.toString())) > 0
    }

    /**
     * Khóa hoặc mở khóa tài khoản người dùng theo [userId] trong bảng `users`.
     */
    fun toggleUserBlocked(userId: Int, blocked: Boolean) {
        val cv = ContentValues().apply { put("is_blocked", if (blocked) 1 else 0) }
        writableDatabase.update("users", cv, "id = ?", arrayOf(userId.toString()))
    }

    /**
     * Chuyển đổi qua lại vai trò `USER` / `ADMIN` cho tài khoản [userId] và trả về vai trò mới.
     */
    fun toggleUserRole(userId: Int): String {
        var nextRole = "USER"
        readableDatabase.rawQuery("SELECT role FROM users WHERE id = ?", arrayOf(userId.toString())).use { c ->
            if (c.moveToFirst()) {
                val cur = c.getString(0)
                nextRole = if (cur == "ADMIN") "USER" else "ADMIN"
            }
        }
        val cv = ContentValues().apply { put("role", nextRole) }
        writableDatabase.update("users", cv, "id = ?", arrayOf(userId.toString()))
        return nextRole
    }

    /**
     * Cộng dồn điểm XP, số từ đã ôn hôm nay và cập nhật chuỗi Streak cho tài khoản [email].
     */
    fun addUserProgress(email: String, xpDelta: Int, reviewedDelta: Int) {
        val user = getUserByEmail(email) ?: return
        val newToday = user.todayReviewed + reviewedDelta
        val newStreak = if (user.streakDays == 0 && reviewedDelta > 0) 1 else user.streakDays
        val newRecord = maxOf(user.streakRecord, newStreak)
        val cv = ContentValues().apply {
            put("xp_total", user.xpTotal + xpDelta)
            put("today_reviewed", newToday)
            put("streak_days", newStreak)
            put("streak_record", newRecord)
        }
        writableDatabase.update("users", cv, "id = ?", arrayOf(user.id.toString()))
    }

    /** Ánh xạ dòng dữ liệu hiện tại của [Cursor] thành đối tượng [UserRecord]. */
    private fun readUser(c: android.database.Cursor): UserRecord = UserRecord(
        id = c.getInt(c.getColumnIndexOrThrow("id")),
        fullname = c.getString(c.getColumnIndexOrThrow("fullname")),
        email = c.getString(c.getColumnIndexOrThrow("email")),
        password = c.getString(c.getColumnIndexOrThrow("password")),
        role = c.getString(c.getColumnIndexOrThrow("role")),
        level = c.getString(c.getColumnIndexOrThrow("level")) ?: "B1 - B2",
        dailyGoal = c.getInt(c.getColumnIndexOrThrow("daily_goal")),
        wordCount = c.getInt(c.getColumnIndexOrThrow("word_count")),
        streakDays = c.getInt(c.getColumnIndexOrThrow("streak_days")),
        streakRecord = c.getInt(c.getColumnIndexOrThrow("streak_record")),
        xpTotal = c.getInt(c.getColumnIndexOrThrow("xp_total")),
        todayReviewed = c.getInt(c.getColumnIndexOrThrow("today_reviewed")),
        isBlocked = c.getInt(c.getColumnIndexOrThrow("is_blocked")) == 1,
        avatarPath = c.getString(c.getColumnIndexOrThrow("avatar_path")) ?: "",
        coverPath = c.getString(c.getColumnIndexOrThrow("cover_path")) ?: ""
    )

    // ==================== WORD OPERATIONS ====================

    /**
     * Lấy danh sách từ vựng đã lưu vào sổ tay cá nhân (`is_in_notebook = 1`), sắp xếp mới nhất trước.
     */
    fun getNotebookWords(): List<WordRecord> {
        val list = ArrayList<WordRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM words WHERE is_in_notebook = 1 ORDER BY created_at DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(readWord(c))
        }
        return list
    }

    /**
     * Lấy toàn bộ từ vựng đã được duyệt hoặc đang có trong sổ tay để phục vụ tra cứu offline.
     */
    fun getDictionaryWords(): List<WordRecord> {
        val list = ArrayList<WordRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM words WHERE approval_status = 'APPROVED' OR is_in_notebook = 1 ORDER BY id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(readWord(c))
        }
        return list
    }

    /**
     * Lấy danh sách từ vựng đóng góp đang chờ Admin duyệt (`approval_status = 'PENDING'`).
     */
    fun getPendingWords(): List<WordRecord> {
        val list = ArrayList<WordRecord>()
        readableDatabase.rawQuery(
            "SELECT * FROM words WHERE approval_status = 'PENDING' ORDER BY id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) list.add(readWord(c))
        }
        return list
    }

    /**
     * Tra cứu chính xác một từ vựng theo tên [wordName] (không phân biệt hoa/thường) bằng truy vấn tham số hóa.
     */
    fun getWordByName(wordName: String): WordRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM words WHERE LOWER(word) = LOWER(?) LIMIT 1",
            arrayOf(wordName.trim())
        ).use { c ->
            if (c.moveToFirst()) return readWord(c)
        }
        return null
    }

    /**
     * Lấy "Từ vựng của ngày" hiển thị trên màn hình chính (mặc định ưu tiên "Serendipity").
     */
    fun getWordOfTheDay(): WordRecord? {
        return getWordByName("Serendipity") ?: getDictionaryWords().firstOrNull()
    }

    /**
     * Thêm từ vựng mới vào bảng `words` và tăng `word_count` cho người đóng góp nếu chưa trùng từ.
     */
    fun addWord(
        word: String,
        phonetic: String,
        pos: String,
        cefr: String,
        topic: String,
        meaning: String,
        exampleEn: String,
        mnemonic: String,
        contributedToSystem: Boolean,
        contributorEmail: String,
        synonyms: String = "",
        antonyms: String = "",
        collocations: String = ""
    ): Long {
        if (getWordByName(word) != null) return -1L
        val cv = ContentValues().apply {
            put("word", word.trim())
            put("phonetic", phonetic.trim())
            put("pos", pos.trim())
            put("cefr", cefr.trim())
            put("topic", topic.trim())
            put("meaning", meaning.trim())
            put("example_en", exampleEn.trim())
            put("example_vi", "")
            put("example2_en", "")
            put("example2_vi", "")
            put("mnemonic", mnemonic.trim())
            put("synonyms", synonyms.trim())
            put("antonyms", antonyms.trim())
            put("collocations", collocations.trim())
            put("grammar_note", "Từ vựng cá nhân lưu offline trên thiết bị.")
            put("language_pack", "EN")
            put("status", "NEW")
            put("ease_factor", 2.5f)
            put("interval_days", 1)
            put("repetitions", 0)
            put("is_bookmarked", 1)
            put("is_in_notebook", 1)
            put("approval_status", if (contributedToSystem) "PENDING" else "APPROVED")
            put("contributor_email", contributorEmail)
            put("created_at", System.currentTimeMillis())
        }
        val rowId = writableDatabase.insert("words", null, cv)
        if (rowId != -1L && contributorEmail.isNotEmpty()) {
            writableDatabase.execSQL(
                "UPDATE users SET word_count = word_count + 1 WHERE LOWER(email) = LOWER(?)",
                arrayOf(contributorEmail)
            )
        }
        return rowId
    }

    /**
     * Truy vấn từ vựng theo [wordId] trong bảng `words`.
     */
    fun getWordById(wordId: Int): WordRecord? {
        readableDatabase.rawQuery(
            "SELECT * FROM words WHERE id = ? LIMIT 1",
            arrayOf(wordId.toString())
        ).use { c ->
            return if (c.moveToFirst()) readWord(c) else null
        }
    }

    /**
     * Cập nhật thông tin từ vựng theo [wordId] trong bảng `words`.
     * Trả về `false` nếu tên từ mới trùng với một từ khác trong kho.
     */
    fun updateWord(
        wordId: Int,
        word: String,
        phonetic: String,
        pos: String,
        cefr: String,
        topic: String,
        meaning: String,
        exampleEn: String,
        mnemonic: String,
        synonyms: String = "",
        antonyms: String = "",
        collocations: String = ""
    ): Boolean {
        val cleanWord = word.trim()
        readableDatabase.rawQuery(
            "SELECT 1 FROM words WHERE LOWER(word) = LOWER(?) AND id != ? LIMIT 1",
            arrayOf(cleanWord, wordId.toString())
        ).use { c ->
            if (c.moveToFirst()) return false
        }

        val cv = ContentValues().apply {
            put("word", cleanWord)
            put("phonetic", phonetic.trim())
            put("pos", pos.trim())
            put("cefr", cefr.trim())
            put("topic", topic.trim())
            put("meaning", meaning.trim())
            put("example_en", exampleEn.trim())
            put("mnemonic", mnemonic.trim())
            put("synonyms", synonyms.trim())
            put("antonyms", antonyms.trim())
            put("collocations", collocations.trim())
        }
        val rows = writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString()))
        return rows > 0
    }

    /**
     * Xóa từ vựng khỏi bảng `words` theo [wordId] và giảm `word_count` của người đóng góp (nếu có).
     */
    fun deleteWord(wordId: Int): Boolean {
        val existing = getWordById(wordId) ?: return false
        val rows = writableDatabase.delete("words", "id = ?", arrayOf(wordId.toString()))
        if (rows > 0 && existing.contributorEmail.isNotEmpty()) {
            writableDatabase.execSQL(
                "UPDATE users SET word_count = MAX(0, word_count - 1) WHERE LOWER(email) = LOWER(?)",
                arrayOf(existing.contributorEmail)
            )
        }
        return rows > 0
    }

    /**
     * Cập nhật trạng thái đánh dấu (bookmark) của từ vựng theo [wordId].
     */
    fun updateWordBookmark(wordId: Int, isBookmarked: Boolean) {
        val cv = ContentValues().apply { put("is_bookmarked", if (isBookmarked) 1 else 0) }
        writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString()))
    }

    /**
     * Cập nhật trạng thái đánh dấu (bookmark) của từ vựng theo tên [wordName].
     */
    fun updateWordBookmarkByName(wordName: String, isBookmarked: Boolean) {
        val cv = ContentValues().apply { put("is_bookmarked", if (isBookmarked) 1 else 0) }
        writableDatabase.update("words", cv, "LOWER(word) = LOWER(?)", arrayOf(wordName.trim()))
    }

    /**
     * Cập nhật chủ đề (topic) phân loại của từ vựng theo [wordId].
     */
    fun updateWordTopic(wordId: Int, topic: String) {
        val cv = ContentValues().apply { put("topic", topic) }
        writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString()))
    }

    /**
     * Lưu kết quả ôn tập thuật toán lặp lại ngắt quãng SM-2 (`ease_factor`, `interval_days`, `repetitions`, `status`)
     * và ghi nhận thời điểm ôn tập `reviewed_at`.
     */
    fun updateWordSrs(wordId: Int, easeFactor: Float, intervalDays: Int, repetitions: Int, status: String) {
        val cv = ContentValues().apply {
            put("ease_factor", easeFactor)
            put("interval_days", intervalDays)
            put("repetitions", repetitions)
            put("status", status)
            put("reviewed_at", System.currentTimeMillis())
        }
        writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString()))
    }

    /**
     * Cập nhật trạng thái kiểm duyệt (`APPROVED` / `PENDING` / `REJECTED`) của từ vựng trong Admin CMS.
     */
    fun setWordApprovalStatus(wordId: Int, status: String) {
        val cv = ContentValues().apply { put("approval_status", status) }
        writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString()))
    }

    /**
     * Cập nhật họ tên, đường dẫn avatar và ảnh bìa cho tài khoản [email] trong bảng `users`.
     */
    fun updateUserProfile(email: String, fullname: String, avatarPath: String, coverPath: String): Boolean {
        val cv = ContentValues().apply {
            put("fullname", fullname.trim())
            put("avatar_path", avatarPath)
            put("cover_path", coverPath)
        }
        return writableDatabase.update("users", cv, "LOWER(email) = ?", arrayOf(email.lowercase())) > 0
    }

    /**
     * Đánh dấu đưa một từ vựng có sẵn trong từ điển vào sổ tay cá nhân (`is_in_notebook = 1`).
     */
    fun addWordToNotebook(wordId: Int): Boolean {
        val cv = ContentValues().apply { put("is_in_notebook", 1) }
        return writableDatabase.update("words", cv, "id = ?", arrayOf(wordId.toString())) > 0
    }

    /**
     * Đếm số lượng từ vựng trong sổ tay đang cần ôn tập (chưa đạt trạng thái `MASTERED`).
     */
    fun getDueReviewCount(): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM words WHERE is_in_notebook = 1 AND approval_status = 'APPROVED' AND status != 'MASTERED'",
            null
        ).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    /**
     * Thống kê số lượng từ trong sổ tay theo 3 mức ghi nhớ: `(NEW, LEARNING, MASTERED)`.
     */
    fun getMemoryCounts(): Triple<Int, Int, Int> {
        var newCount = 0
        var learningCount = 0
        var masteredCount = 0
        readableDatabase.rawQuery(
            "SELECT status, COUNT(*) FROM words WHERE is_in_notebook = 1 GROUP BY status",
            null
        ).use { c ->
            while (c.moveToNext()) {
                when (c.getString(0)) {
                    "NEW" -> newCount = c.getInt(1)
                    "LEARNING" -> learningCount = c.getInt(1)
                    "MASTERED" -> masteredCount = c.getInt(1)
                }
            }
        }
        return Triple(newCount, learningCount, masteredCount)
    }

    /**
     * Đếm tổng số từ vựng hiện có trong sổ tay cá nhân.
     */
    fun getNotebookWordCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM words WHERE is_in_notebook = 1", null).use { c ->
            if (c.moveToFirst()) return c.getInt(0)
        }
        return 0
    }

    /**
     * Tổng hợp số liệu học tập trong tuần tính từ mốc [weekStartMs]: số từ thêm mới, đã thuộc,
     * chỉ số SM-2 trung bình và phân bố theo trình độ CEFR / từ loại.
     */
    fun getWeeklyWordStats(weekStartMs: Long): WeeklyWordStats {
        val words = getNotebookWords()
        var addedInWeek = 0
        var masteredInWeek = 0
        var notMasteredInWeek = 0
        var totalMastered = 0
        var bookmarkedCount = 0
        var sumEf = 0f
        var sumInterval = 0
        val cefrMap = linkedMapOf("A1-A2" to 0, "B1-B2" to 0, "C1-C2" to 0)
        val posMap = linkedMapOf<String, Int>()

        words.forEach { w ->
            val addedThisWeek = w.createdAt >= weekStartMs
            val reviewedThisWeek = w.reviewedAt >= weekStartMs
            val isMastered = w.status == "MASTERED"

            if (addedThisWeek) addedInWeek++
            if (isMastered) {
                totalMastered++
                if (reviewedThisWeek || (w.reviewedAt == 0L && addedThisWeek)) masteredInWeek++
            } else {
                if (reviewedThisWeek || addedThisWeek) notMasteredInWeek++
            }
            if (w.isBookmarked) bookmarkedCount++
            sumEf += w.easeFactor
            sumInterval += w.intervalDays

            val cefrGroup = when {
                w.cefr.startsWith("A", ignoreCase = true) -> "A1-A2"
                w.cefr.startsWith("B", ignoreCase = true) -> "B1-B2"
                else -> "C1-C2"
            }
            cefrMap[cefrGroup] = (cefrMap[cefrGroup] ?: 0) + 1

            val posKey = w.pos.ifBlank { "Khác" }
            posMap[posKey] = (posMap[posKey] ?: 0) + 1
        }

        val total = words.size
        return WeeklyWordStats(
            addedInWeek = addedInWeek,
            masteredInWeek = masteredInWeek,
            notMasteredInWeek = notMasteredInWeek,
            totalNotebook = total,
            totalMastered = totalMastered,
            totalNotMastered = total - totalMastered,
            dueReviewCount = getDueReviewCount(),
            bookmarkedCount = bookmarkedCount,
            avgEaseFactor = if (total > 0) sumEf / total else 2.5f,
            avgIntervalDays = if (total > 0) sumInterval / total else 0,
            cefrBreakdown = cefrMap,
            posBreakdown = posMap
        )
    }

    /**
     * Đếm số lượt ôn tập mỗi ngày trong 7 ngày của tuần tính từ [weekStartMs] để vẽ biểu đồ.
     */
    fun getWeeklyDailyReviewCounts(weekStartMs: Long): IntArray {
        val counts = IntArray(7)
        val dayMs = 86_400_000L
        readableDatabase.rawQuery(
            "SELECT reviewed_at FROM words WHERE is_in_notebook = 1 AND reviewed_at >= ?",
            arrayOf(weekStartMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val reviewedAt = c.getLong(0)
                val dayIndex = ((reviewedAt - weekStartMs) / dayMs).toInt()
                if (dayIndex in 0..6) {
                    counts[dayIndex]++
                }
            }
        }
        return counts
    }

    /** Ánh xạ dòng dữ liệu hiện tại của [Cursor] thành đối tượng [WordRecord]. */
    private fun readWord(c: android.database.Cursor): WordRecord {
        val synRaw = c.getString(c.getColumnIndexOrThrow("synonyms")).orEmpty()
        val antRaw = c.getString(c.getColumnIndexOrThrow("antonyms")).orEmpty()
        val colRaw = c.getString(c.getColumnIndexOrThrow("collocations")).orEmpty()

        return WordRecord(
            id = c.getInt(c.getColumnIndexOrThrow("id")),
            word = c.getString(c.getColumnIndexOrThrow("word")),
            phonetic = c.getString(c.getColumnIndexOrThrow("phonetic")).orEmpty(),
            pos = c.getString(c.getColumnIndexOrThrow("pos")).orEmpty(),
            cefr = c.getString(c.getColumnIndexOrThrow("cefr")).orEmpty(),
            topic = c.getString(c.getColumnIndexOrThrow("topic")).orEmpty(),
            meaning = c.getString(c.getColumnIndexOrThrow("meaning")),
            exampleEn = c.getString(c.getColumnIndexOrThrow("example_en")).orEmpty(),
            exampleVi = c.getString(c.getColumnIndexOrThrow("example_vi")).orEmpty(),
            example2En = c.getString(c.getColumnIndexOrThrow("example2_en")).orEmpty(),
            example2Vi = c.getString(c.getColumnIndexOrThrow("example2_vi")).orEmpty(),
            mnemonic = c.getString(c.getColumnIndexOrThrow("mnemonic")).orEmpty(),
            synonyms = synRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            antonyms = antRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            collocations = colRaw.split("|").map { it.trim() }.filter { it.isNotEmpty() },
            grammarNote = c.getString(c.getColumnIndexOrThrow("grammar_note")).orEmpty(),
            languagePack = c.getString(c.getColumnIndexOrThrow("language_pack")).orEmpty(),
            status = c.getString(c.getColumnIndexOrThrow("status")).orEmpty(),
            easeFactor = c.getFloat(c.getColumnIndexOrThrow("ease_factor")),
            intervalDays = c.getInt(c.getColumnIndexOrThrow("interval_days")),
            repetitions = c.getInt(c.getColumnIndexOrThrow("repetitions")),
            isBookmarked = c.getInt(c.getColumnIndexOrThrow("is_bookmarked")) == 1,
            isInNotebook = c.getInt(c.getColumnIndexOrThrow("is_in_notebook")) == 1,
            approvalStatus = c.getString(c.getColumnIndexOrThrow("approval_status")).orEmpty(),
            contributorEmail = c.getString(c.getColumnIndexOrThrow("contributor_email")).orEmpty(),
            createdAt = c.getColumnIndex("created_at").let { idx -> if (idx >= 0) c.getLong(idx) else 0L },
            reviewedAt = c.getColumnIndex("reviewed_at").let { idx -> if (idx >= 0) c.getLong(idx) else 0L }
        )
    }

    // ==================== SEARCH HISTORY ====================

    /**
     * Lấy tối đa [limit] từ khóa tra cứu gần đây nhất từ bảng `search_history`.
     */
    fun getRecentSearches(limit: Int = 6): List<String> {
        val list = ArrayList<String>()
        readableDatabase.rawQuery(
            "SELECT query FROM search_history ORDER BY searched_at DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) list.add(c.getString(0))
        }
        return list
    }

    /**
     * Lưu hoặc cập nhật thời gian tra cứu từ khóa [query] vào bảng `search_history`.
     */
    fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val cv = ContentValues().apply {
            put("query", q)
            put("searched_at", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("search_history", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /**
     * Xóa toàn bộ lịch sử tra cứu trong bảng `search_history`.
     */
    fun clearSearchHistory() {
        writableDatabase.delete("search_history", null, null)
    }

    // ==================== ADMIN CMS: PACKS & ISSUES ====================

    /**
     * Lấy danh sách gói từ vựng mẫu trong bảng `study_packs` cho Admin CMS.
     */
    fun getStudyPacks(): List<StudyPackRecord> {
        val list = ArrayList<StudyPackRecord>()
        readableDatabase.rawQuery("SELECT * FROM study_packs ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    StudyPackRecord(
                        id = c.getInt(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        isPublished = c.getInt(c.getColumnIndexOrThrow("is_published")) == 1
                    )
                )
            }
        }
        return list
    }

    /**
     * Bật hoặc tắt trạng thái phát hành (`is_published`) của gói từ vựng [packId].
     */
    fun setStudyPackPublished(packId: Int, published: Boolean) {
        val cv = ContentValues().apply { put("is_published", if (published) 1 else 0) }
        writableDatabase.update("study_packs", cv, "id = ?", arrayOf(packId.toString()))
    }

    /**
     * Lấy danh sách các báo lỗi từ vựng từ bảng `issue_reports`.
     */
    fun getIssueReports(): List<IssueRecord> {
        val list = ArrayList<IssueRecord>()
        readableDatabase.rawQuery("SELECT * FROM issue_reports ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    IssueRecord(
                        id = c.getInt(c.getColumnIndexOrThrow("id")),
                        word = c.getString(c.getColumnIndexOrThrow("word")),
                        description = c.getString(c.getColumnIndexOrThrow("description")),
                        isResolved = c.getInt(c.getColumnIndexOrThrow("is_resolved")) == 1
                    )
                )
            }
        }
        return list
    }

    /**
     * Đánh dấu đã xử lý xong báo lỗi có mã [issueId].
     */
    fun resolveIssueReport(issueId: Int) {
        val cv = ContentValues().apply { put("is_resolved", 1) }
        writableDatabase.update("issue_reports", cv, "id = ?", arrayOf(issueId.toString()))
    }

    // ==================== OFFLINE EXPORT BACKUP (.CSV / .JSON) ====================

    /**
     * Xuất toàn bộ từ vựng trong từ điển ra file CSV (`TuDienCaNhan_Offline_Backup.csv`) tại [targetDir]
     * kèm BOM UTF-8 để mở chuẩn tiếng Việt trên Excel; trả về cặp `(File, số lượng từ)`.
     */
    fun exportWordsToCsv(targetDir: File): Pair<File, Int> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val file = File(targetDir, "TuDienCaNhan_Offline_Backup.csv")
        val words = getDictionaryWords()
        // Thêm ký tự BOM (\uFEFF) đầu file để Excel nhận diện đúng mã hóa UTF-8 tiếng Việt
        val sb = StringBuilder("\uFEFFword,phonetic,pos,cefr,topic,meaning,status,ease_factor,interval_days,repetitions\n")
        words.forEach { w ->
            sb.append(csvEscape(w.word)).append(',')
                .append(csvEscape(w.phonetic)).append(',')
                .append(csvEscape(w.pos)).append(',')
                .append(csvEscape(w.cefr)).append(',')
                .append(csvEscape(w.topic)).append(',')
                .append(csvEscape(w.meaning)).append(',')
                .append(csvEscape(w.status)).append(',')
                .append(w.easeFactor).append(',')
                .append(w.intervalDays).append(',')
                .append(w.repetitions).append('\n')
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        return file to words.size
    }

    /**
     * Xuất toàn bộ từ vựng và thông số SM-2 ra file JSON (`SRS_Vocabulary_Offline.json`) tại [targetDir];
     * trả về cặp `(File, số lượng từ)`.
     */
    fun exportWordsToJson(targetDir: File): Pair<File, Int> {
        if (!targetDir.exists()) targetDir.mkdirs()
        val file = File(targetDir, "SRS_Vocabulary_Offline.json")
        val words = getDictionaryWords()
        val arr = JSONArray()
        words.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("word", w.word)
                    put("phonetic", w.phonetic)
                    put("pos", w.pos)
                    put("cefr", w.cefr)
                    put("topic", w.topic)
                    put("meaning", w.meaning)
                    put("exampleEn", w.exampleEn)
                    put("mnemonic", w.mnemonic)
                    put("status", w.status)
                    put("easeFactor", w.easeFactor.toDouble())
                    put("intervalDays", w.intervalDays)
                    put("repetitions", w.repetitions)
                    put("isBookmarked", w.isBookmarked)
                }
            )
        }
        file.writeText(arr.toString(2), Charsets.UTF_8)
        return file to words.size
    }

    /** Bọc chuỗi trong dấu ngoặc kép và escape dấu `"` theo chuẩn CSV. */
    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    companion object {
        private const val DATABASE_NAME = "cassavas_offline.db"
        private const val DATABASE_VERSION = 5

        @Volatile
        private var instance: AppDatabaseHelper? = null

        /**
         * Trả về thể hiện Singleton duy nhất của [AppDatabaseHelper] (an toàn đa luồng).
         */
        fun getInstance(context: Context): AppDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: AppDatabaseHelper(context).also { instance = it }
            }
        }
    }
}
