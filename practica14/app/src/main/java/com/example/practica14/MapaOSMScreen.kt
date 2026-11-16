package com.example.practica14

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.practica14.data.AppDatabase
import com.example.practica14.data.MarcadorEntity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

/**
 * Fuente de tiles: mirror oficial de OpenStreetMap (tile.openstreetmap.de).
 *
 * Se usa en lugar de tile.openstreetmap.org porque ese servidor devuelve el
 * tile de bloqueo ("403 Access blocked") a las peticiones de esta aplicacion.
 * Este mirror distribuye los mismos datos de OpenStreetMap, sin clave API.
 */
private val fuenteTiles: XYTileSource = XYTileSource(
    "OSM-DE",
    0, 19, 256, ".png",
    arrayOf(
        "https://tile.openstreetmap.de/",
        "https://a.tile.openstreetmap.de/",
        "https://b.tile.openstreetmap.de/"
    ),
    "OpenStreetMap contributors",
    TileSourcePolicy(6, 0)
)

/**
 * Practica 14 - GPS y Mapas (OpenStreetMap / OSMdroid).
 *
 * Flujo completo:
 *   1. Solicitud del permiso de ubicacion en tiempo de ejecucion, con manejo
 *      de aprobacion y de denegacion (pantalla con acceso a Ajustes).
 *   2. Lectura de latitud y longitud con FusedLocationProviderClient.
 *   3. Mapa interactivo con marcador fijo en la posicion obtenida y camara
 *      centrada automaticamente en la ubicacion actual.
 *
 * RETO:
 *   Fase 1 - Icono de ubicacion en rojo (Vector Asset) aplicado a
 *            MyLocationNewOverlay con setPersonIcon/setDirectionArrow.
 *   Fase 2 - Marcadores persistidos con Room: un toque largo sobre el mapa
 *            abre un dialogo para tituladr el punto y guardarlo. La lista se
 *            observe como Flow, asi que el mapa se repinta solo y los
 *            marcadores sobreviven a un reinicio de la aplicacion.
 */
@Composable
fun MapaOSMScreen() {
    val context = LocalContext.current

    // --- Estado de permisos ---
    var permisoConcedido by remember { mutableStateOf(false) }
    var permisoDenegado by remember { mutableStateOf(false) }

    // --- Estado de coordenadas (FusedLocationProviderClient) ---
    var latitud by remember { mutableStateOf<Double?>(null) }
    var longitud by remember { mutableStateOf<Double?>(null) }

    // --- Mapa ---
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var camaraCentrada by remember { mutableStateOf(false) }

    // --- RETO Fase 2: marcadores persistidos con Room ---
    val dao = remember { AppDatabase.obtener(context).marcadorDao() }
    val marcadores by dao.todos().collectAsState(initial = emptyList())
    val alcance = rememberCoroutineScope()

    // Punto elegido con toque largo, a la espera de titulo
    var puntoPendiente by remember { mutableStateOf<GeoPoint?>(null) }
    var tituloPendiente by remember { mutableStateOf("") }

    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    // Lanzador de solicitud de permiso en tiempo de ejecucion
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        permisoConcedido = isGranted
        permisoDenegado = !isGranted
    }

    // Se verifica el permiso al iniciar la aplicacion
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            permisoConcedido = true
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // --- Ciclo de vida del proveedor de localizacion ---
    // Se suscribe con permiso concedido y se da de baja en onDispose.
    DisposableEffect(permisoConcedido) {
        if (!permisoConcedido) {
            onDispose { }
        } else {
            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc: Location? = result.lastLocation
                    if (loc != null) {
                        latitud = loc.latitude
                        longitud = loc.longitude
                    }
                }
            }

            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(2000L)
                .build()

            try {
                fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
                // Ultima posicion conocida, para responder sin esperar
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    if (loc != null) {
                        latitud = loc.latitude
                        longitud = loc.longitude
                    }
                }
            } catch (e: SecurityException) {
                // Permiso revocado en caliente: no se puede consultar
            }

            onDispose {
                fusedClient.removeLocationUpdates(callback)
            }
        }
    }

    // --- Pantalla de denegacion del permiso ---
    if (permisoDenegado && !permisoConcedido) {
        PermisoDenegadoScreen(
            onAbrirAjustes = {
                val intent = Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", context.packageName, null)
                )
                context.startActivity(intent)
            },
            onReintentar = {
                permisoDenegado = false
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {

        // ---------- Mapa interactivo ----------
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(fuenteTiles)
                    setMultiTouchControls(true)
                    controller.setZoom(17.0)
                    // Los Mochis, Sinaloa (punto de partida antes de la primera senal)
                    controller.setCenter(GeoPoint(25.7905, -108.9875))

                    // RETO Fase 2: toque largo sobre el mapa para guardar un punto
                    val receiver = object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean = false

                        override fun longPressHelper(p: GeoPoint?): Boolean {
                            if (p != null) {
                                tituloPendiente = ""
                                puntoPendiente = p
                            }
                            return true
                        }
                    }
                    overlays.add(MapEventsOverlay(ctx, receiver))
                }
            },
            update = { map ->
                mapView = map

                if (permisoConcedido) {
                    // Punto azul de posicion en tiempo real, con icono rojo (RETO Fase 1)
                    if (map.overlays.none { it is MyLocationNewOverlay }) {
                        val locationOverlay =
                            MyLocationNewOverlay(GpsMyLocationProvider(context), map)

                        val iconoRojo = ContextCompat
                            .getDrawable(context, R.drawable.ic_ubicacion_roja)
                            ?.toBitmap()
                        if (iconoRojo != null) {
                            locationOverlay.setPersonIcon(iconoRojo)
                            locationOverlay.setDirectionIcon(iconoRojo)
                        }

                        locationOverlay.enableMyLocation()
                        map.overlays.add(locationOverlay)
                    }

                    // Marcador fijo en la coordenada obtenida por FusedLocation
                    val lat = latitud
                    val lon = longitud
                    if (lat != null && lon != null) {
                        val punto = GeoPoint(lat, lon)

                        val marcadorExistente = map.overlays
                            .filterIsInstance<Marker>()
                            .firstOrNull { it.title == "Mi ubicacion" }

                        if (marcadorExistente == null) {
                            val marcador = Marker(map)
                            marcador.position = punto
                            marcador.title = "Mi ubicacion"
                            marcador.snippet = "Lat %.6f / Lon %.6f".format(lat, lon)
                            marcador.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            map.overlays.add(marcador)
                        } else {
                            marcadorExistente.position = punto
                        }

                        // La camara viaja a la ubicacion en la primera senal
                        if (!camaraCentrada) {
                            map.controller.setZoom(18.0)
                            map.controller.setCenter(punto)
                            camaraCentrada = true
                        }
                    }

                    // --- RETO Fase 2: refleja en el mapa lo que hay en Room ---
                    val idsEnMapa = marcadores.map { it.id }.toSet()

                    // Se quitan los que ya no estan en la base de datos
                    map.overlays.removeAll { overlay ->
                        overlay is Marker &&
                                overlay.relatedObject is Long &&
                                (overlay.relatedObject as Long) !in idsEnMapa
                    }

                    // Se agregan los que llegaron nuevos
                    marcadores.forEach { entidad ->
                        val yaPuesto = map.overlays.any { overlay ->
                            overlay is Marker && overlay.relatedObject == entidad.id
                        }
                        if (!yaPuesto) {
                            val marcador = Marker(map)
                            marcador.position = GeoPoint(entidad.latitud, entidad.longitud)
                            marcador.title = entidad.titulo
                            marcador.snippet = "Lat %.6f / Lon %.6f"
                                .format(entidad.latitud, entidad.longitud)
                            marcador.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            marcador.relatedObject = entidad.id
                            map.overlays.add(marcador)
                        }
                    }

                    map.invalidate()
                }
            }
        )

        // ---------- Lectura de coordenadas ----------
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xE6101820))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "FUSED LOCATION PROVIDER",
                    color = Color(0xFF80CBC4),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                if (latitud != null && longitud != null) {
                    Text(
                        text = "Lat: %.6f".format(latitud!!),
                        color = Color(0xFFFF8A65),
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Lon: %.6f".format(longitud!!),
                        color = Color(0xFF64B5F6),
                        fontSize = 16.sp,
                        fontFamily = FontFamily.Monospace
                    )
                } else {
                    Text(
                        text = if (permisoConcedido) "Obteniendo senal GPS..."
                        else "Esperando permiso de ubicacion",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 14.sp
                    )
                }
            }
        }

        // ---------- Indicador del RETO Fase 2 ----------
        Text(
            text = "Mantén presionado el mapa para guardar un marcador (${marcadores.size})",
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 92.dp)
                .background(Color(0xCC101820), RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // ---------- Boton para re-centrar la camara ----------
        if (latitud != null && longitud != null) {
            Button(
                onClick = {
                    val map = mapView ?: return@Button
                    map.controller.setZoom(18.0)
                    map.controller.setCenter(GeoPoint(latitud!!, longitud!!))
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "Centrar en mi ubicacion",
                    tint = Color.White
                )
                Text(text = "  Centrar en mi ubicacion")
            }
        }
    }

    // ---------- Dialogo del RETO Fase 2: titulo del marcador ----------
    val punto = puntoPendiente
    if (punto != null) {
        AlertDialog(
            onDismissRequest = { puntoPendiente = null },
            title = { Text(text = "Nuevo marcador") },
            text = {
                Column {
                    Text(
                        text = "Lat %.6f / Lon %.6f".format(punto.latitude, punto.longitude),
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    OutlinedTextField(
                        value = tituloPendiente,
                        onValueChange = { tituloPendiente = it },
                        label = { Text(text = "Titulo del punto") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val titulo = tituloPendiente.trim().ifEmpty { "Marcador" }
                        val lat = punto.latitude
                        val lon = punto.longitude
                        alcance.launch {
                            dao.insertar(
                                MarcadorEntity(latitud = lat, longitud = lon, titulo = titulo)
                            )
                        }
                        puntoPendiente = null
                    }
                ) {
                    Text(text = "Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { puntoPendiente = null }) {
                    Text(text = "Cancelar")
                }
            }
        )
    }
}

/** Pantalla que gestiona la denegacion del permiso de ubicacion. */
@Composable
private fun PermisoDenegadoScreen(
    onAbrirAjustes: () -> Unit,
    onReintentar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101820))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.LocationOn,
            contentDescription = null,
            tint = Color(0xFFFF8A65),
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Text(
            text = "Permiso de ubicacion denegado",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Para mostrar tu posicion en el mapa necesitamos acceso a la " +
                    "ubicacion del dispositivo. Puedes concederlo desde Ajustes.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
        )
        Button(onClick = onAbrirAjustes) {
            Text(text = "Abrir Ajustes")
        }
        TextButton(onClick = onReintentar) {
            Text(text = "Solicitar permiso de nuevo", color = Color(0xFF80CBC4))
        }
    }
}

/** Comprueba si el proveedor de ubicacion del sistema esta encendido. */
fun ubicacionActivada(context: android.content.Context): Boolean {
    val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as LocationManager
    return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
}
