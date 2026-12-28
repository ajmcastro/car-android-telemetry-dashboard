package io.github.ajmcastro.telemetrydashboard.carapp.cards

import androidx.annotation.StringRes
import androidx.car.app.CarContext
import androidx.car.app.annotations.RequiresCarApi
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridSection
import androidx.car.app.model.Header
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.ajmcastro.telemetrydashboard.R
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Live
import io.github.ajmcastro.telemetrydashboard.carapp.screens.LiveScreen
import io.github.ajmcastro.telemetrydashboard.carapp.screens.Page
import io.github.ajmcastro.telemetrydashboard.data.history.History
import io.github.ajmcastro.telemetrydashboard.data.history.Track
import io.github.ajmcastro.telemetrydashboard.domain.model.Signal
import io.github.ajmcastro.telemetrydashboard.domain.trips.FuelUse
import io.github.ajmcastro.telemetrydashboard.domain.trips.Trip
import io.github.ajmcastro.telemetrydashboard.domain.trips.TripPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A page of drawn instruments that fills the screen. */
@RequiresCarApi(8)
class CardsScreen(carContext: CarContext, live: Live, private val page: Page) : LiveScreen<Section>(carContext, live) {
    private val decks = Decks(carContext, live)
    private var pictures = emptyMap<Card, CarIcon>()

    /** The demo's own drive. */
    private var invented = Track()
    private val track get() = if (live.snapshots.value.demo) invented else History.of(carContext).track.value

    override val pace = 3_000L

    init {
        if (page == Page.VEHICLE) lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    if (live.snapshots.value.demo) invented = invent()
                    delay(STEP)
                }
            }
        }
    }

    /** A demo isn't recorded, so its lines begin when the page opens. */
    private fun invent(): Track {
        val car = live.snapshots.value
        val now = live.clock()
        val distance = car.current(Signal.DISTANCE) ?: 0.0
        val fuel = car.current(Signal.FUEL)
        val point = TripPoint(now, car.current(Signal.SPEED) ?: 0.0, distance, fuel = fuel, outside = car.current(Signal.OUTSIDE_TEMPERATURE))
        val trip = invented.trip ?: Trip(start = now, end = now, fuelFrom = fuel)
        return Track(
            trip.copy(end = now, distance = distance, movingMillis = now - trip.start, fuelNow = fuel), (invented.points + point).takeLast(POINTS), FuelUse(distance, 0.0),
        )
    }

    public override fun lines(): List<Section> = when (page) {
        Page.WEATHER -> decks.hours()
        Page.AHEAD -> decks.ahead()
        Page.ALERTS -> decks.rules()
        Page.VEHICLE -> decks.gauges(track)
    }

    override fun onGetTemplate(): Template {
        val sections = show()
        // Drawing is quick, but most cards stay the same.
        pictures = sections.flatMap { it.cards }.distinct().associateWith { pictures[it] ?: CarIcon.Builder(IconCompat.createWithBitmap(it.draw())).build() }
        val title = carContext.getString(page.title)
        return SectionedItemTemplate.Builder()
            .setHeader(
                Header.Builder().setStartHeaderAction(Action.BACK)
                    .setTitle(if (live.snapshots.value.demo) carContext.getString(R.string.vehicle_demo, title) else title).build(),
            )
            .apply {
                for (section in sections) addSection(
                    GridSection.Builder().setTitle(section.title).setItemSize(GridSection.ITEM_SIZE_EXTRA_LARGE).apply {
                        // The words are in the picture: a title of its own must not change while the page is open.
                        for (card in section.cards) addItem(GridItem.Builder().setImage(pictures.getValue(card), GridItem.IMAGE_TYPE_LARGE).build())
                    }.build(),
                )
            }
            .build()
    }

    @get:StringRes
    private val Page.title
        get() = when (this) {
            Page.WEATHER -> R.string.deck_weather
            Page.AHEAD -> R.string.ahead_title
            Page.ALERTS -> R.string.now_alerts_title
            Page.VEHICLE -> R.string.gauges_title
        }

    private companion object {
        const val STEP = 5_000L
        const val POINTS = 720
    }
}
