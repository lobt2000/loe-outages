package ua.loe.outages.ui.add

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import ua.loe.outages.R
import ua.loe.outages.ui.components.LoeTopBar

private const val MAX_CITY_RESULTS = 80

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAddressScreen(
    onDone: () -> Unit,
    onBack: () -> Unit,
    vm: AddAddressViewModel = viewModel(),
) {
    val goBack = { if (!vm.back()) onBack() }
    BackHandler(onBack = goBack)

    Scaffold(
        topBar = {
            LoeTopBar(
                title = stringResource(R.string.add_address_title),
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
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
            if (vm.loading) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            }
            vm.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::retry) { Text(stringResource(R.string.action_retry)) }
            }

            when (vm.step) {
                AddStep.City -> {
                    val filtered = remember(vm.cities, vm.cityQuery) {
                        val q = vm.cityQuery.trim()
                        vm.cities.filter {
                            q.isEmpty() || it.name.contains(q, ignoreCase = true) ||
                                it.otg?.name?.contains(q, ignoreCase = true) == true
                        }.take(MAX_CITY_RESULTS)
                    }
                    SearchStep(stringResource(R.string.add_step_city), vm.cityQuery, { vm.cityQuery = it }, stringResource(R.string.add_step_city_hint))
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(filtered, key = { it.id }) { c ->
                            ListRow(c.name, c.otg?.name, enabled = !vm.loading) { vm.selectCity(c) }
                        }
                    }
                }

                AddStep.Street -> {
                    val filtered = remember(vm.streets, vm.streetQuery) {
                        val q = vm.streetQuery.trim()
                        vm.streets.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                    }
                    SearchStep(stringResource(R.string.add_step_street, vm.city?.name.orEmpty()), vm.streetQuery, { vm.streetQuery = it }, stringResource(R.string.add_step_street_hint))
                    LazyColumn {
                        items(filtered, key = { it.id }) { s ->
                            ListRow(s.name, null, enabled = !vm.loading) { vm.selectStreet(s) }
                        }
                    }
                }

                AddStep.Building -> {
                    val filtered = remember(vm.buildings, vm.buildingQuery) {
                        val q = vm.buildingQuery.trim()
                        vm.buildings.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) }
                    }
                    SearchStep(stringResource(R.string.add_step_building, vm.street?.name.orEmpty()), vm.buildingQuery, { vm.buildingQuery = it }, stringResource(R.string.add_step_building_hint))
                    LazyColumn {
                        items(filtered, key = { it.name }) { b ->
                            ListRow(b.name, b.groups.joinToString { "${it.group} (${it.count})" }) { vm.selectBuilding(b) }
                        }
                    }
                }

                AddStep.Group -> {
                    Text(stringResource(R.string.add_step_group), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.add_step_group_desc), style = MaterialTheme.typography.bodySmall)
                    LazyColumn {
                        items(vm.building?.realGroups.orEmpty(), key = { it.group }) { g ->
                            ListRow(stringResource(R.string.add_group_accounts, g.group, g.count), null) { vm.selectGroup(g.group) }
                        }
                    }
                }

                AddStep.Label -> {
                    Text(stringResource(R.string.address_label_title), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = vm.label,
                        onValueChange = { vm.label = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.address_label_hint)) },
                        singleLine = true,
                    )
                    Text(
                        stringResource(R.string.add_group_summary, vm.group ?: stringResource(R.string.group_not_in_schedule)),
                        Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { vm.save(onDone) },
                        enabled = !vm.saving,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.action_save)) }
                }
            }
        }
    }
}

@Composable
private fun SearchStep(
    title: String,
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        singleLine = true,
    )
}

/** A tappable list row with an optional secondary line. */
@Composable
private fun ListRow(
    title: String,
    subtitle: String?,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(12.dp),
    ) {
        Text(title)
        if (!subtitle.isNullOrEmpty()) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
