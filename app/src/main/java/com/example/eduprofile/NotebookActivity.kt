package com.example.eduprofile

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class NotebookActivity : AppCompatActivity() {

    private lateinit var mainRoot: View
    private lateinit var bottomNavContainer: LinearLayout
    private lateinit var btnAddWord: FrameLayout

    // Topic Cards
    private lateinit var topicCardIT: LinearLayout
    private lateinit var topicCardComm: LinearLayout
    private lateinit var topicCardIELTS: LinearLayout
    private lateinit var topicCardIdioms: LinearLayout

    // Filter Chips
    private lateinit var chipFilterAll: TextView
    private lateinit var chipFilterNew: TextView
    private lateinit var chipFilterLearning: TextView
    private lateinit var chipFilterMastered: TextView

    // Vocab Cards
    private lateinit var cardVocab1: LinearLayout
    private lateinit var cardVocab2: LinearLayout
    private lateinit var cardVocab3: LinearLayout

    // Bottom Navigation
    private lateinit var navHome: LinearLayout
    private lateinit var navLookup: LinearLayout
    private lateinit var navNotebook: LinearLayout
    private lateinit var navSRS: LinearLayout
    private lateinit var navStats: LinearLayout
    private lateinit var navAccount: LinearLayout

    private var selectedTopic: String? = null
    private var selectedStatus: String = "ALL" // ALL, NEW, LEARNING, MASTERED

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_notebook)

        setControl()
        setupWindowInsets()
        setEvent()
    }

    private fun setControl() {
        mainRoot = findViewById(R.id.main)
        bottomNavContainer = findViewById(R.id.bottomNavContainer)
        btnAddWord = findViewById(R.id.btnAddWord)

        topicCardIT = findViewById(R.id.topicCardIT)
        topicCardComm = findViewById(R.id.topicCardComm)
        topicCardIELTS = findViewById(R.id.topicCardIELTS)
        topicCardIdioms = findViewById(R.id.topicCardIdioms)

        chipFilterAll = findViewById(R.id.chipFilterAll)
        chipFilterNew = findViewById(R.id.chipFilterNew)
        chipFilterLearning = findViewById(R.id.chipFilterLearning)
        chipFilterMastered = findViewById(R.id.chipFilterMastered)

        cardVocab1 = findViewById(R.id.cardVocab1)
        cardVocab2 = findViewById(R.id.cardVocab2)
        cardVocab3 = findViewById(R.id.cardVocab3)

        navHome = findViewById(R.id.navHome)
        navLookup = findViewById(R.id.navLookup)
        navNotebook = findViewById(R.id.navNotebook)
        navSRS = findViewById(R.id.navSRS)
        navStats = findViewById(R.id.navStats)
        navAccount = findViewById(R.id.navAccount)
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            val padTop = (8 * resources.displayMetrics.density).toInt()
            val padHoriz = (4 * resources.displayMetrics.density).toInt()
            bottomNavContainer.setPadding(padHoriz, padTop, padHoriz, systemBars.bottom + padTop)
            insets
        }
    }

    private fun setEvent() {
        btnAddWord.setOnClickListener {
            startActivity(Intent(this, AddWordActivity::class.java))
        }

        // Topic Cards selection
        topicCardIT.setOnClickListener { toggleTopic("IT", topicCardIT) }
        topicCardComm.setOnClickListener { toggleTopic("COMM", topicCardComm) }
        topicCardIELTS.setOnClickListener { toggleTopic("IELTS", topicCardIELTS) }
        topicCardIdioms.setOnClickListener { toggleTopic("IDIOMS", topicCardIdioms) }

        // Status Filter Chips
        chipFilterAll.setOnClickListener {
            selectedStatus = "ALL"
            selectStatusFilter(chipFilterAll)
            applyFilters()
        }

        chipFilterNew.setOnClickListener {
            selectedStatus = "NEW"
            selectStatusFilter(chipFilterNew)
            applyFilters()
            Toast.makeText(this, "Chưa có từ mới hôm nay; hãy tra từ để thêm vào sổ tay!", Toast.LENGTH_SHORT).show()
        }

        chipFilterLearning.setOnClickListener {
            selectedStatus = "LEARNING"
            selectStatusFilter(chipFilterLearning)
            applyFilters()
        }

        chipFilterMastered.setOnClickListener {
            selectedStatus = "MASTERED"
            selectStatusFilter(chipFilterMastered)
            applyFilters()
        }

        // Vocab cards clicks -> Open WordDetailActivity
        cardVocab1.setOnClickListener { openWordDetail("Serendipity") }
        cardVocab2.setOnClickListener { openWordDetail("Resilient") }
        cardVocab3.setOnClickListener { openWordDetail("Idempotent") }

        // Bottom Navigation
        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }

        navLookup.setOnClickListener {
            startActivity(Intent(this, LookupActivity::class.java))
            finish()
        }

        navNotebook.setOnClickListener {
            Toast.makeText(this, "Đang ở màn hình Sổ tay cá nhân", Toast.LENGTH_SHORT).show()
        }

        navSRS.setOnClickListener {
            startActivity(Intent(this, FlashcardActivity::class.java))
            finish()
        }

        navStats.setOnClickListener {
            startActivity(Intent(this, StatsActivity::class.java))
            finish()
        }

        navAccount.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
            finish()
        }
    }

    private fun openWordDetail(word: String) {
        val intent = Intent(this, WordDetailActivity::class.java).apply {
            putExtra("EXTRA_WORD", word)
        }
        startActivity(intent)
    }

    private fun toggleTopic(topicKey: String, clickedCard: LinearLayout) {
        val topicCards = listOf(topicCardIT, topicCardComm, topicCardIELTS, topicCardIdioms)
        if (selectedTopic == topicKey) {
            selectedTopic = null
            topicCards.forEach { it.setBackgroundResource(R.drawable.bg_topic_card) }
            Toast.makeText(this, "Hiển thị tất cả chủ đề", Toast.LENGTH_SHORT).show()
        } else {
            selectedTopic = topicKey
            topicCards.forEach {
                if (it == clickedCard) {
                    it.setBackgroundResource(R.drawable.bg_topic_card_selected)
                } else {
                    it.setBackgroundResource(R.drawable.bg_topic_card)
                }
            }

            val toastMsg = when (topicKey) {
                "IT" -> "Bộ sưu tập: Chuyên ngành IT (2 từ)"
                "IELTS" -> "Bộ sưu tập: IELTS Reading & Academic (1 từ)"
                "COMM" -> "Bộ sưu tập: Giao tiếp hàng ngày (3 từ)"
                else -> "Bộ sưu tập: Idioms & Phrasal Verbs (1 từ)"
            }
            Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show()
        }
        applyFilters()
    }

    private fun applyFilters() {
        // cardVocab1: Serendipity -> IELTS, LEARNING
        // cardVocab2: Resilient -> IT, MASTERED
        // cardVocab3: Idempotent -> IT, LEARNING
        val show1Topic = selectedTopic == null || selectedTopic == "IELTS" || selectedTopic == "COMM"
        val show2Topic = selectedTopic == null || selectedTopic == "IT" || selectedTopic == "COMM"
        val show3Topic = selectedTopic == null || selectedTopic == "IT" || selectedTopic == "COMM" || selectedTopic == "IDIOMS"

        val show1Status = selectedStatus == "ALL" || selectedStatus == "LEARNING"
        val show2Status = selectedStatus == "ALL" || selectedStatus == "MASTERED"
        val show3Status = selectedStatus == "ALL" || selectedStatus == "LEARNING"

        cardVocab1.visibility = if (show1Topic && show1Status) View.VISIBLE else View.GONE
        cardVocab2.visibility = if (show2Topic && show2Status) View.VISIBLE else View.GONE
        cardVocab3.visibility = if (show3Topic && show3Status) View.VISIBLE else View.GONE
    }

    private fun selectStatusFilter(activeChip: TextView) {
        val chips = listOf(chipFilterAll, chipFilterNew, chipFilterLearning, chipFilterMastered)
        for (chip in chips) {
            if (chip == activeChip) {
                chip.setBackgroundResource(R.drawable.bg_chip_purple)
                chip.setTextColor(ContextCompat.getColor(this, R.color.white))
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_white)
                chip.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            }
        }
    }
}
