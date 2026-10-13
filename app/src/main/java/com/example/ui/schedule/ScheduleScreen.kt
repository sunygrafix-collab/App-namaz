package com.example.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.CalculationMethod
import com.example.calculator.JuristicMethod
import com.example.calculator.PrayerCalculator
import com.example.data.model.UserSettings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IslamicEmerald
import com.example.ui.theme.IslamicGreenPrimary
import java.text.SimpleDateFormat
import java.util.*

data class CityPreset(val name: String, val lat: Double, val lng: Double)

val POPULAR_CITIES = listOf(
    CityPreset("Karachi, PK", 24.8607, 67.0011),
    CityPreset("Lahore, PK", 31.5204, 74.3587),
    CityPreset("Islamabad, PK", 33.6844, 73.0479),
    CityPreset("Makkah, SA", 21.3891, 39.8579),
    CityPreset("Madinah, SA", 24.5247, 39.5692),
    CityPreset("Dubai, AE", 25.2048, 55.2708),
    CityPreset("London, UK", 51.5074, -0.1278),
    CityPreset("New York, US", 40.7128, -74.0060),
    CityPreset("Cairo, EG", 30.0444, 31.2357),
    CityPreset("Istanbul, TR", 41.0082, 28.9784),
    CityPreset("Jakarta, ID", -6.2088, 106.8456)
)

@Composable
fun ScheduleScreen(
    currentSettings: UserSettings,
    onCitySelected: (CityPreset) -> Unit
) {
    var selectedDayOffset by remember { mutableIntStateOf(0) }
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val dayFormat = remember { SimpleDateFormat("EEE, MMM dd", Locale.getDefault()) }

    val calcMethod = remember(currentSettings.calculationMethod) {
        try { CalculationMethod.valueOf(currentSettings.calculationMethod) } catch (e: Exception) { CalculationMethod.KARACHI }
    }
    val juristic = remember(currentSettings.juristicMethod) {
        try { JuristicMethod.valueOf(currentSettings.juristicMethod) } catch (e: Exception) { JuristicMethod.HANAFI }
    }

    // Next 7 days list
    val calendarDays = remember {
        (0..6).map { offset ->
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
            offset to cal
        }
    }

    val selectedCal = calendarDays[selectedDayOffset].second
    val year = selectedCal.get(Calendar.YEAR)
    val month = selectedCal.get(Calendar.MONTH) + 1
    val day = selectedCal.get(Calendar.DAY_OF_MONTH)

    val prayerTimes = remember(selectedDayOffset, currentSettings.latitude, currentSettings.longitude, calcMethod, juristic) {
        PrayerCalculator.calculatePrayerTimes(
            year = year,
            month = month,
            day = day,
            latitude = currentSettings.latitude,
            longitude = currentSettings.longitude,
            method = calcMethod,
            juristic = juristic
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // Header Title
        item {
            Column {
                Text(
                    text = "Weekly Prayer Schedule",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Calculated according to ${calcMethod.displayName}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // City Selector Chips
        item {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = IslamicEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Current City: ${currentSettings.manualCityName}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(POPULAR_CITIES) { city ->
                        val isSelected = currentSettings.manualCityName.startsWith(city.name.take(6))
                        FilterChip(
                            selected = isSelected,
                            onClick = { onCitySelected(city) },
                            label = { Text(city.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IslamicGreenPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        // Day Selector Tabs
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(calendarDays) { (offset, cal) ->
                    val isSelected = offset == selectedDayOffset
                    val isToday = offset == 0
                    val tabText = if (isToday) "Today" else SimpleDateFormat("EEE d", Locale.getDefault()).format(cal.time)

                    SuggestionChip(
                        onClick = { selectedDayOffset = offset },
                        label = { Text(tabText, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = if (isSelected) GoldAccent else MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        }

        // Selected Date Banner
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dayFormat.format(selectedCal.time),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Prayer Timetable Cards
        item {
            val prayerItems = listOf(
                "Fajr" to prayerTimes.fajrEpochMs,
                "Sunrise" to prayerTimes.sunriseEpochMs,
                "Dhuhr" to prayerTimes.dhuhrEpochMs,
                "Asr" to prayerTimes.asrEpochMs,
                "Maghrib" to prayerTimes.maghribEpochMs,
                "Isha" to prayerTimes.ishaEpochMs
            )

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().testTag("schedule_table_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    prayerItems.forEachIndexed { index, (name, epochMs) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = name,
                                fontSize = 16.sp,
                                fontWeight = if (name == "Sunrise") FontWeight.Normal else FontWeight.SemiBold,
                                color = if (name == "Sunrise") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = timeFormat.format(Date(epochMs)),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (name == "Sunrise") MaterialTheme.colorScheme.onSurfaceVariant else GoldAccent
                            )
                        }
                        if (index < prayerItems.size - 1) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }
                    }
                }
            }
        }
    }
}
