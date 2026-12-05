package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.repository.QLinkRepository
import com.example.export.ReportExporter
import com.example.ui.components.ExportFormat
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LinkDetailScreen
import com.example.ui.theme.QLinkWatcherTheme
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.LinkDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class MainActivity : ComponentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels()
    private val linkDetailViewModel: LinkDetailViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        var sharedUrl: String? = null
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                sharedUrl = text.trim()
                dashboardViewModel.logCustomLink(
                    url = sharedUrl,
                    sourceApp = "Dibagikan ke qlinkwatcher",
                    title = "Tautan Dibagikan"
                )
            }
        }

        setContent {
            QLinkWatcherTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    QLinkAppNavigation(
                        dashboardViewModel = dashboardViewModel,
                        linkDetailViewModel = linkDetailViewModel,
                        sharedUrl = sharedUrl,
                        onExportReport = { format -> exportReport(format) }
                    )
                }
            }
        }
    }

    private fun exportReport(format: ExportFormat) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val repository = QLinkRepository.getInstance(applicationContext)
                val visits = repository.getAllVisitsSnapshot()
                val summaries = repository.getDistinctLinksSummarySnapshot()

                if (visits.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MainActivity, "Belum ada riwayat untuk diekspor", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                when (format) {
                    ExportFormat.CSV -> {
                        val fileUri = ReportExporter.generateCsv(this@MainActivity, visits)
                        withContext(Dispatchers.Main) {
                            ReportExporter.shareFile(
                                context = this@MainActivity,
                                fileUri = fileUri,
                                mimeType = "text/csv",
                                title = "Laporan Aktivitas Internet (CSV) - qlinkwatcher"
                            )
                        }
                    }
                    ExportFormat.PDF -> {
                        val fileUri = ReportExporter.generatePdf(this@MainActivity, visits, summaries)
                        withContext(Dispatchers.Main) {
                            ReportExporter.shareFile(
                                context = this@MainActivity,
                                fileUri = fileUri,
                                mimeType = "application/pdf",
                                title = "Laporan Aktivitas Internet (PDF) - qlinkwatcher"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Gagal mengekspor laporan: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}

@Composable
fun QLinkAppNavigation(
    dashboardViewModel: DashboardViewModel,
    linkDetailViewModel: LinkDetailViewModel,
    sharedUrl: String?,
    onExportReport: (ExportFormat) -> Unit
) {
    val navController = rememberNavController()

    LaunchedEffect(sharedUrl) {
        if (!sharedUrl.isNullOrBlank()) {
            val encoded = URLEncoder.encode(sharedUrl, StandardCharsets.UTF_8.toString())
            navController.navigate("detail/$encoded")
        }
    }

    NavHost(
        navController = navController,
        startDestination = "dashboard"
    ) {
        composable("dashboard") {
            DashboardScreen(
                viewModel = dashboardViewModel,
                onNavigateToDetail = { url ->
                    val encoded = URLEncoder.encode(url, StandardCharsets.UTF_8.toString())
                    navController.navigate("detail/$encoded")
                },
                onNavigateToAnalytics = {
                    navController.navigate("analytics")
                },
                onExportReport = onExportReport
            )
        }

        composable(
            route = "detail/{encodedUrl}",
            arguments = listOf(navArgument("encodedUrl") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedUrl = backStackEntry.arguments?.getString("encodedUrl") ?: ""
            val decodedUrl = try {
                URLDecoder.decode(encodedUrl, StandardCharsets.UTF_8.toString())
            } catch (_: Exception) {
                encodedUrl
            }

            LinkDetailScreen(
                url = decodedUrl,
                viewModel = linkDetailViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable("analytics") {
            AnalyticsScreen(
                viewModel = dashboardViewModel,
                onBack = { navController.popBackStack() },
                onExportReport = onExportReport
            )
        }
    }
}
