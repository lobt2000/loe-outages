package ua.loe.outages.ui.add

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.R
import ua.loe.outages.data.api.CityDto
import ua.loe.outages.data.api.StreetDto
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.BuildingOption
import ua.loe.outages.work.RefreshWorker

enum class AddStep { City, Street, Building, Group, Label }

/** Wizard state lives here so it survives rotation and is not refetched on every recreation. */
class AddAddressViewModel(
    private val repo: AddressRepository = AddressRepository(store = LoeApp.instance.dataStore),
) : ViewModel() {

    var step by mutableStateOf(AddStep.City); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    var cities by mutableStateOf<List<CityDto>>(emptyList()); private set
    var streets by mutableStateOf<List<StreetDto>>(emptyList()); private set
    var buildings by mutableStateOf<List<BuildingOption>>(emptyList()); private set

    var city by mutableStateOf<CityDto?>(null); private set
    var street by mutableStateOf<StreetDto?>(null); private set
    var building by mutableStateOf<BuildingOption?>(null); private set
    var group by mutableStateOf<String?>(null); private set

    var cityQuery by mutableStateOf("")
    var streetQuery by mutableStateOf("")
    var buildingQuery by mutableStateOf("")
    var label by mutableStateOf("")

    /** The last failed load, re-run by [retry]. */
    private var lastLoad: (suspend () -> Unit)? = null
    private var loadJob: Job? = null

    init {
        load { cities = repo.loadAllCities() }
    }

    fun retry() {
        lastLoad?.let { load(it) }
    }

    fun selectCity(c: CityDto) {
        city = c
        load {
            streets = repo.loadStreets(c.id)
            streetQuery = ""
            step = AddStep.Street
        }
    }

    fun selectStreet(s: StreetDto) {
        val c = city ?: return
        street = s
        load {
            buildings = repo.loadBuildings(c.id, s.id)
            buildingQuery = ""
            step = AddStep.Building
        }
    }

    fun selectBuilding(b: BuildingOption) {
        building = b
        val real = b.realGroups
        group = real.firstOrNull()?.group
        if (real.size > 1) {
            step = AddStep.Group
        } else {
            goToLabel()
        }
    }

    fun selectGroup(g: String) {
        group = g
        goToLabel()
    }

    private fun goToLabel() {
        label = defaultLabel()
        step = AddStep.Label
    }

    private fun defaultLabel(): String =
        LoeApp.instance.getString(R.string.address_street_building, street?.name.orEmpty(), building?.name.orEmpty())

    /** Steps back inside the wizard; returns false when already at the first step. */
    fun back(): Boolean {
        loadJob?.cancel()
        loading = false
        error = null
        step = when (step) {
            AddStep.City -> return false
            AddStep.Street -> AddStep.City
            AddStep.Building -> AddStep.Street
            AddStep.Group -> AddStep.Building
            AddStep.Label -> if ((building?.realGroups?.size ?: 0) > 1) AddStep.Group else AddStep.Building
        }
        return true
    }

    var saving by mutableStateOf(false); private set

    fun save(onSaved: () -> Unit) {
        if (saving) return // double tap would add the address twice
        val c = city ?: return
        val s = street ?: return
        val b = building ?: return
        saving = true
        viewModelScope.launch {
            repo.saveAddress(repo.newAddress(label = label.ifBlank { defaultLabel() }.trim(), city = c, street = s, building = b.name, group = group))
            RefreshWorker.enqueueNow(LoeApp.instance)
            onSaved()
        }
    }

    private fun load(block: suspend () -> Unit) {
        loadJob?.cancel()
        lastLoad = block
        loadJob = viewModelScope.launch {
            loading = true
            error = null
            try {
                block()
                lastLoad = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: LoeApp.instance.getString(R.string.error_generic)
            } finally {
                // A cancelled job must not clear the spinner of the job that replaced it.
                if (isActive) loading = false
            }
        }
    }
}
