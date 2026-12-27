package fr.pierresdefrance.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.pierresdefrance.R
import fr.pierresdefrance.data.MonumentDetail

@Composable
fun DiscoveryApp(vm: DiscoveryViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.MAP) }
    val context=LocalContext.current
    val onOpenLink: (String) -> Unit = { open(context, it) }
    val onDirections: (MonumentDetail) -> Unit = { m ->
        open(context, "geo:0,0?q=${m.latitude},${m.longitude}(${Uri.encode(m.name)})", true)
    }
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    fun permitted()=listOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION).any {
        ContextCompat.checkSelfPermission(context,it)==PackageManager.PERMISSION_GRANTED
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if(permitted()) vm.locate() else vm.message("Localisation refusée. Vous pouvez explorer toute la France et rechercher un monument.")
    }
    val drawPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (permitted()) vm.drawMonument() else vm.drawPermissionDenied()
    }
    fun locate() {
        if(permitted()) vm.locate() else permission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION))
    }
    DisposableEffect(lifecycle) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_START && permitted()) vm.locate(center=false)
            if(event==Lifecycle.Event.ON_STOP) vm.stopLocation()
        }
        lifecycle.addObserver(observer)
        if(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && permitted()) vm.locate(center=false)
        onDispose { lifecycle.removeObserver(observer); vm.stopLocation() }
    }
    val snackbar=remember { SnackbarHostState() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); vm.message(null) } }
    BackHandler(enabled=tab!=Tab.MAP || state.selectedId!=null || state.mapChoices.isNotEmpty()) {
        if(state.selectedId!=null || state.mapChoices.isNotEmpty()) vm.dismiss() else tab=Tab.MAP
    }
    Scaffold(snackbarHost={ SnackbarHost(snackbar) },bottomBar={
        DiscoveryNavigation(tab) { tab = it }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if(state.loading) {
                Column(Modifier.align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Icon(HeritageIcons.Monument,null,Modifier.size(44.dp),tint=MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.app_name),style=MaterialTheme.typography.headlineMedium)
                    CircularProgressIndicator(); Text("Préparation du catalogue local…")
                }
            } else if(state.fatal) {
                Text(state.message ?: "Catalogue indisponible",Modifier.align(Alignment.Center).padding(32.dp))
            } else {
                MapScreen(state,vm,tab==Tab.MAP)
                if(tab==Tab.MAP) {
                    Surface(Modifier.align(Alignment.TopCenter).padding(12.dp).fillMaxWidth(),shape=RoundedCornerShape(18.dp),shadowElevation=3.dp) {
                        Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)) {
                            AddressSearchBox(state, vm::editAddress, vm::searchAddress, vm::usePlace)
                        }
                    }
                    Column(Modifier.align(Alignment.BottomEnd).padding(end=16.dp,bottom=44.dp),horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        state.nearby?.let { n ->
                            FilledTonalButton(onClick={vm.search("");tab=Tab.LIST}) { Text("${n.count} monuments à moins de ${n.radius.toInt()} km") }
                        }
                        FloatingActionButton(onClick={locate()},containerColor=MaterialTheme.colorScheme.surface) {
                            if(state.locating) CircularProgressIndicator(Modifier.size(24.dp),strokeWidth=2.dp)
                            else Icon(HeritageIcons.Locate,"Recentrer sur ma position")
                        }
                    }
                } else when (tab) {
                    Tab.LIST -> MonumentList(state, vm::search, vm::select, vm::more)
                    Tab.DISCOVER -> {
                        LaunchedEffect(Unit) { vm.openDiscovery() }
                        DrawScreen(state.draw, vm::changeDrawScope, onDraw = {
                            if (state.draw.scope == DrawScope.CurrentRegion && !permitted()) {
                                drawPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION))
                            } else vm.drawMonument()
                        }, onOpenLink = onOpenLink, onDirections = onDirections, onMap = { position -> vm.focus(position); tab=Tab.MAP })
                    }
                    Tab.HELP -> HelpScreen()
                    Tab.MAP -> Unit
                }
            }
        }
    }
    MonumentSheets(state, vm::select, vm::dismiss, onOpenLink, onDirections) { position ->
        vm.focus(position)
        tab = Tab.MAP
        vm.dismiss()
    }
}

private fun open(context: Context,url: String,chooser: Boolean=false) {
    val uri=Uri.parse(url)
    if(uri.scheme !in setOf("https","http","geo")) return
    try {
        val intent=Intent(Intent.ACTION_VIEW,uri)
        if(chooser && intent.resolveActivity(context.packageManager)==null) {
            Toast.makeText(context,"Aucune application d’itinéraire n’est installée.",Toast.LENGTH_LONG).show()
            return
        }
        context.startActivity(if(chooser) Intent.createChooser(intent,"Ouvrir l’itinéraire avec") else intent)
    } catch(_: ActivityNotFoundException) { Toast.makeText(context,"Aucune application compatible n’est installée.",Toast.LENGTH_LONG).show() }
      catch(_: SecurityException) { Toast.makeText(context,"Ce lien n’a pas pu être ouvert.",Toast.LENGTH_LONG).show() }
}
