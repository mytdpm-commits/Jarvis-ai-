package com.example.ui.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.CitySearchResult
import com.example.ui.WeatherUiState
import com.example.ui.dashboard.InfoRow
import com.example.ui.dashboard.hudTextFieldColors
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.HudPanel
import com.example.ui.theme.IceBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.PureWhite
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WeatherScreen(
    weatherState: WeatherUiState,
    cityResults: List<CitySearchResult>,
    currentCity: String,
    onRefresh: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onUseCoordinates: (Double, Double, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var locationNotice by remember { mutableStateOf<String?>(null) }

    @SuppressLint("MissingPermission")
    fun fetchCoarseLocation() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        if (loc != null) {
            locationNotice = null
            onUseCoordinates(loc.latitude, loc.longitude, "Current Location")
        } else {
            locationNotice = "No cached location found. Search your city manually below."
        }
    }

    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchCoarseLocation()
        else locationNotice = "Location permission denied. You can still search any city manually."
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("WEATHER TELEMETRY", style = MaterialTheme.typography.titleLarge, color = IceBlue)
                Text("Live Open-Meteo data • $currentCity", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("refresh_weather_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh weather", tint = NeonCyan)
            }
        }

        // Main Weather Card
        HudPanel(title = "Current Conditions", icon = Icons.Rounded.Cloud) {
            when (weatherState) {
                WeatherUiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.size(12.dp))
                        Text("Fetching live forecast...", color = TextSecondary)
                    }
                }
                is WeatherUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = StatusError, modifier = Modifier.size(36.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Weather Unavailable", style = MaterialTheme.typography.titleMedium, color = StatusError)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(weatherState.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRefresh,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) { Text("RETRY") }
                    }
                }
                is WeatherUiState.Success -> {
                    val d = weatherState.data
                    val updatedText = SimpleDateFormat("HH:mm, dd MMM", Locale.getDefault()).format(Date(d.updatedAtMs))
                    Text(d.cityName.uppercase(), style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "${d.temperatureC}°C",
                            style = MaterialTheme.typography.displayLarge,
                            color = PureWhite
                        )
                        Column(modifier = Modifier.padding(bottom = 4.dp)) {
                            Text(d.condition, style = MaterialTheme.typography.titleMedium, color = IceBlue)
                            Text(if (d.isDay) "Daytime" else "Nighttime", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricTile(Icons.Rounded.Thermostat, "FEELS LIKE", "${d.apparentTempC}°C", Modifier.weight(1f))
                        MetricTile(Icons.Rounded.WaterDrop, "HUMIDITY", "${d.humidityPercent}%", Modifier.weight(1f))
                        MetricTile(Icons.Rounded.Air, "WIND", "${d.windSpeedKmh} km/h", Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    InfoRow("Last Updated", updatedText)
                }
            }
        }

        // City search / location
        HudPanel(title = "Location Control", icon = Icons.Rounded.Search) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onSearchCities(it)
                    },
                    placeholder = { Text("Search city (e.g., Hyderabad, Vijayawada)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_city_input")
                )
            }
            if (cityResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                cityResults.forEach { city ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectCity(city)
                                query = ""
                            }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(city.name, style = MaterialTheme.typography.bodyMedium, color = IceBlue)
                        Text(
                            listOf(city.admin, city.country).filter { it.isNotBlank() }.joinToString(", "),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) fetchCoarseLocation()
                    else locLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("use_location_button")
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("USE APPROXIMATE LOCATION", color = NeonCyan, style = MaterialTheme.typography.labelMedium)
            }
            locationNotice?.let {
                Spacer(modifier = Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun MetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}
