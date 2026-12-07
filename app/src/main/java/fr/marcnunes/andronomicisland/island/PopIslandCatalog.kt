package fr.marcnunes.andronomicisland.island

import android.content.Context
import android.os.BatteryManager
import fr.marcnunes.andronomicisland.R
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

object PopIslandCatalog {

    const val CYCLE_LENGTH = 8

    fun content(context: Context, index: Int): IslandContent.Pop {
        val appContext = context.applicationContext
        return when (Math.floorMod(index, CYCLE_LENGTH)) {
            0 -> clockPop()
            1 -> datePop()
            2 -> batteryPop(appContext)
            3 -> IslandContent.Pop(appContext.randomFrom(R.array.pop_greetings))
            4 -> IslandContent.Pop(appContext.randomFrom(R.array.pop_quotes))
            5 -> IslandContent.Pop(appContext.randomFrom(R.array.pop_emojis))
            6 -> IslandContent.Pop(appContext.getString(R.string.pop_text), R.drawable.ic_island)
            else -> clockWithSecondsPop()
        }
    }

    private fun clockPop(): IslandContent.Pop =
        IslandContent.Pop(
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            R.drawable.ic_clock
        )

    private fun clockWithSecondsPop(): IslandContent.Pop =
        IslandContent.Pop(
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()),
            R.drawable.ic_clock
        )

    private fun datePop(): IslandContent.Pop =
        IslandContent.Pop(
            DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date()),
            R.drawable.ic_clock
        )

    private fun batteryPop(context: Context): IslandContent.Pop {
        val batteryManager =
            context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val percent = batteryManager
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        return if (percent in 1..100) {
            IslandContent.Pop("$percent%", R.drawable.ic_bolt)
        } else {
            clockPop()
        }
    }

    private fun Context.randomFrom(resId: Int): String =
        resources.getStringArray(resId).random()
}
