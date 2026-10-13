package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.PrayerDao
import com.example.data.dao.SettingsDao
import com.example.data.model.AyahQuote
import com.example.data.model.PrayerRecord
import com.example.data.model.UserSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [PrayerRecord::class, UserSettings::class, AyahQuote::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun prayerDao(): PrayerDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "namaz_lock_db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val database = getInstance(context)
                            database.settingsDao().insertOrUpdate(UserSettings())
                            prepopulateAyahs(database.prayerDao())
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun prepopulateAyahs(dao: PrayerDao) {
            val quotes = listOf(
                AyahQuote(
                    arabicText = "حَافِظُوا عَلَى الصَّلَوَاتِ وَالصَّلَاةِ الْوُسْطَىٰ وَقُومُوا لِلَّهِ قَانِتِينَ",
                    englishTranslation = "Maintain with care the [obligatory] prayers and [in particular] the middle prayer and stand before Allah, devoutly obedient.",
                    reference = "Surah Al-Baqarah (2:238)"
                ),
                AyahQuote(
                    arabicText = "وَأَقِمِ الصَّلَاةَ لِذِكْرِي",
                    englishTranslation = "And establish prayer for My remembrance.",
                    reference = "Surah Taha (20:14)"
                ),
                AyahQuote(
                    arabicText = "إِنَّ الصَّلَاةَ تَنْهَىٰ عَنِ الْفَحْشَاءِ وَالْمُنكَرِ",
                    englishTranslation = "Indeed, prayer prohibits immorality and wrongdoing, and the remembrance of Allah is greater.",
                    reference = "Surah Al-Ankabut (29:45)"
                ),
                AyahQuote(
                    arabicText = "قَدْ أَفْلَحَ الْمُؤْمِنُونَ الَّذِينَ هُمْ فِي صَلَاتِهِمْ خَاشِعُونَ",
                    englishTranslation = "Certainly will the believers have succeeded: They who are during their prayer humbly submissive.",
                    reference = "Surah Al-Mu'minun (23:1-2)"
                ),
                AyahQuote(
                    arabicText = "أَقْرَبُ مَا يَكُونُ الْعَبْدُ مِنْ رَبِّهِ وَهُوَ سَاجِدٌ فَأَكْثِرُوا الدُّعَاءَ",
                    englishTranslation = "The closest that a servant comes to his Lord is when he is prostrating himself, so make plenty of supplication.",
                    reference = "Sahih Muslim"
                ),
                AyahQuote(
                    arabicText = "وَاسْتَعِينُوا بِالصَّبْرِ وَالصَّلَاةِ",
                    englishTranslation = "And seek help through patience and prayer.",
                    reference = "Surah Al-Baqarah (2:45)"
                )
            )
            dao.insertAyahs(quotes)
        }
    }
}
