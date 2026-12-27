package fr.pierresdefrance.ui

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.pierresdefrance.data.*
import fr.pierresdefrance.domain.Bounds
import fr.pierresdefrance.domain.Position
import fr.pierresdefrance.location.LocationProvider
import fr.pierresdefrance.location.RegionLocator

class DiscoveryViewModel @JvmOverloads constructor(
    application: Application,
    addresses: AddressSearch? = null,
) : AndroidViewModel(application) {
    private val db = MonumentDatabase.open(application)
    private val services = androidServices(application)
    private val presenter = DiscoveryPresenter(
        scope = viewModelScope,
        repository = MonumentRepository(db),
        addresses = addresses ?: services.addresses,
        discovery = DiscoveryCatalogue(application.assets, db.monuments()),
        currentPosition = LocationProvider(application)::current,
        regionAt = RegionLocator(application.assets)::codeAt,
        resolveImage = services.images::resolve,
        resolveText = services.wikipedia::resolve,
        elapsedMillis = SystemClock::elapsedRealtime,
        onDrawFailure = { Log.w("DiscoveryViewModel", "Could not draw a monument", it) },
    )

    val state = presenter.state
    fun viewport(bounds: Bounds, zoom: Double) = presenter.viewport(bounds, zoom)
    fun search(query: String) = presenter.search(query)
    fun more() = presenter.more()
    fun selectOnMap(id: Long) = presenter.selectOnMap(id)
    fun select(id: Long) = presenter.select(id)
    fun dismiss() = presenter.dismiss()
    fun focus(position: Position, zoom: Double = 15.5) = presenter.focus(position, zoom)
    fun openDiscovery() = presenter.openDiscovery()
    fun changeDrawScope(scope: DrawScope) = presenter.changeDrawScope(scope)
    fun drawPermissionDenied() = presenter.drawPermissionDenied()
    fun drawMonument() = presenter.drawMonument()
    fun editAddress(query: String) = presenter.editAddress(query)
    fun searchAddress() = presenter.searchAddress()
    fun usePlace(place: AddressPlace) = presenter.usePlace(place)
    fun locate(center: Boolean = true) = presenter.locate(center)
    fun stopLocation() = presenter.stopLocation()
    fun message(text: String?) = presenter.message(text)

    override fun onCleared() {
        services.close()
        db.close()
    }
}
