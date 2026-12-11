package ua.loe.outages.ui.add

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.loe.outages.LoeApp
import ua.loe.outages.data.api.CityDto
import ua.loe.outages.data.api.StreetDto
import ua.loe.outages.data.repo.AddressRepository
import ua.loe.outages.data.repo.BuildingOption
import ua.loe.outages.data.repo.GroupCount

private enum class Step { City, Street, Building, Group, Label }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAddressScreen(onDone: () -> Unit, onBack: () -> Unit) {
    val repo = remember { AddressRepository(store = LoeApp.instance.dataStore) }
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf(Step.City) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var cities by remember { mutableStateOf<List<CityDto>>(emptyList()) }
    var cityQuery by remember { mutableStateOf("") }
    var city by remember { mutableStateOf<CityDto?>(null) }

    var streets by remember { mutableStateOf<List<StreetDto>>(emptyList()) }
    var streetQuery by remember { mutableStateOf("") }
    var street by remember { mutableStateOf<StreetDto?>(null) }

    var buildings by remember { mutableStateOf<List<BuildingOption>>(emptyList()) }
    var buildingQuery by remember { mutableStateOf("") }
    var building by remember { mutableStateOf<BuildingOption?>(null) }

    var group by remember { mutableStateOf<String?>(null) }
    var label by remember { mutableStateOf("") }

    fun loadCities() {
        scope.launch {
            loading = true
            error = null
            runCatching { repo.loadAllCities() }
                .onSuccess { cities = it }
                .onFailure { error = it.message ?: "Помилка" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadCities() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Додати адресу") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Button(onClick = {
                    when (step) {
                        Step.City -> loadCities()
                        Step.Street -> scope.launch {
                            loading = true
                            error = null
                            runCatching { repo.loadStreets(city!!.id) }
                                .onSuccess { streets = it; step = Step.Street }
                                .onFailure { e -> error = e.message }
                            loading = false
                        }
                        Step.Building -> scope.launch {
                            loading = true
                            error = null
                            runCatching { repo.loadBuildings(city!!.id, street!!.id) }
                                .onSuccess { buildings = it }
                                .onFailure { e -> error = e.message }
                            loading = false
                        }
                        else -> Unit
                    }
                }) { Text("Повторити") }
            }

            when (step) {
                Step.City -> {
                    Text("Населений пункт", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = { cityQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Назва (Громада)") },
                        singleLine = true,
                    )
                    val filtered = cities.filter {
                        val q = cityQuery.trim()
                        q.isEmpty() || it.name.contains(q, ignoreCase = true) ||
                            (it.otg?.name?.contains(q, ignoreCase = true) == true)
                    }.take(80)
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(filtered, key = { it.id }) { c ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        city = c
                                        scope.launch {
                                            loading = true
                                            error = null
                                            runCatching { repo.loadStreets(c.id) }
                                                .onSuccess {
                                                    streets = it
                                                    step = Step.Street
                                                }
                                                .onFailure { e -> error = e.message }
                                            loading = false
                                        }
                                    }
                                    .padding(12.dp),
                            ) {
                                Text(c.name)
                                c.otg?.name?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }

                Step.Street -> {
                    Text("Вулиця · ${city?.name}", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = streetQuery,
                        onValueChange = { streetQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Пошук вулиці") },
                        singleLine = true,
                    )
                    val filtered = streets.filter {
                        streetQuery.isBlank() || it.name.contains(streetQuery, ignoreCase = true)
                    }
                    LazyColumn {
                        items(filtered, key = { it.id }) { s ->
                            Text(
                                s.name,
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        street = s
                                        scope.launch {
                                            loading = true
                                            error = null
                                            runCatching { repo.loadBuildings(city!!.id, s.id) }
                                                .onSuccess {
                                                    buildings = it
                                                    step = Step.Building
                                                }
                                                .onFailure { e -> error = e.message }
                                            loading = false
                                        }
                                    }
                                    .padding(12.dp),
                            )
                        }
                    }
                }

                Step.Building -> {
                    Text("Будинок · вул. ${street?.name}", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = buildingQuery,
                        onValueChange = { buildingQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Номер будинку") },
                        singleLine = true,
                    )
                    val filtered = buildings.filter {
                        buildingQuery.isBlank() || it.name.contains(buildingQuery, ignoreCase = true)
                    }
                    LazyColumn {
                        items(filtered, key = { it.name }) { b ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        building = b
                                        val real = b.groups.filterNot {
                                            it.group.equals("Не входить", ignoreCase = true)
                                        }
                                        when {
                                            real.size > 1 -> {
                                                group = real.first().group
                                                step = Step.Group
                                            }
                                            real.size == 1 -> {
                                                group = real.first().group
                                                label = "вул. ${street!!.name}, ${b.name}"
                                                step = Step.Label
                                            }
                                            else -> {
                                                group = null
                                                label = "вул. ${street!!.name}, ${b.name}"
                                                step = Step.Label
                                            }
                                        }
                                    }
                                    .padding(12.dp),
                            ) {
                                Text(b.name)
                                Text(
                                    b.groups.joinToString { "${it.group} (${it.count})" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }

                Step.Group -> {
                    Text("Оберіть групу ГПВ", style = MaterialTheme.typography.titleMedium)
                    Text("У будинку кілька груп — оберіть свою", style = MaterialTheme.typography.bodySmall)
                    val options = building!!.groups.filterNot {
                        it.group.equals("Не входить", ignoreCase = true)
                    }
                    LazyColumn {
                        items(options) { g: GroupCount ->
                            Text(
                                "${g.group} · ${g.count} рахунків",
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        group = g.group
                                        label = "вул. ${street!!.name}, ${building!!.name}"
                                        step = Step.Label
                                    }
                                    .padding(12.dp),
                            )
                        }
                    }
                }

                Step.Label -> {
                    Text("Назва адреси", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Дім, робота…") },
                        singleLine = true,
                    )
                    Text(
                        "Група: ${group ?: "не входить у графік"}",
                        Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val addr = repo.newAddress(
                                    label = label,
                                    city = city!!,
                                    street = street!!,
                                    building = building!!.name,
                                    group = group,
                                )
                                repo.saveAddress(addr)
                                RefreshWorkerEnqueue()
                                onDone()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Зберегти") }
                }
            }
        }
    }
}

private fun RefreshWorkerEnqueue() {
    ua.loe.outages.work.RefreshWorker.enqueueNow(LoeApp.instance)
}
