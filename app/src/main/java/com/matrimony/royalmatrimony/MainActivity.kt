package com.matrimony.royalmatrimony

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.viewinterop.AndroidView
import com.matrimony.royalmatrimony.ui.theme.RoyalmatrimonyTheme
import kotlinx.coroutines.delay

const val URL_TO_LOAD = "https://royalmatrimony.in"

class MainActivity : ComponentActivity() {
    private var webView: WebView? = null
    private var showExitDialog by mutableStateOf(false) // State to control dialog visibility

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val onBackPressedCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView?.canGoBack() == true) {
                    webView?.goBack()
                } else {
                    // If WebView cannot go back, show the exit confirmation dialog
                    showExitDialog = true
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, onBackPressedCallback)

        setContent {
            RoyalmatrimonyTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) { // Ensure Box fills the screen for Dialog overlay
                        WebViewScreen(
                            modifier = Modifier.padding(innerPadding),
                            onWebViewReady = { createdWebView ->
                                webView = createdWebView
                            }
                        )

                        if (showExitDialog) {
                            ExitConfirmationDialog(
                                onConfirmExit = {
                                    showExitDialog = false
                                    // Disable the callback and call finish() to close the app
                                    onBackPressedCallback.isEnabled = false
                                    finish() // or onBackPressedDispatcher.onBackPressed() if you prefer
                                },
                                onDismiss = {
                                    showExitDialog = false
                                    // Re-enable the callback if the user cancels,
                                    // so it can be triggered again.
                                    onBackPressedCallback.isEnabled = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExitConfirmationDialog(onConfirmExit: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, // User dismissed by clicking outside or back button
        title = { Text("Confirm Exit") },
        text = { Text("Do you really want to close the app?") },
        confirmButton = {
            TextButton(onClick = onConfirmExit) {
                Text("Yes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("No")
            }
        }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewScreen(
    modifier: Modifier = Modifier,
    onWebViewReady: (WebView) -> Unit
) {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(isInternetAvailable(context)) }
    var showNoInternetDialog by remember { mutableStateOf(!isOnline) }
    var localWebView: WebView? = null
    var isLoading by remember { mutableStateOf(true) } // State to track loading

    LaunchedEffect(Unit) {
        while (true) {
            val currentlyOnline = isInternetAvailable(context)
            if (currentlyOnline != isOnline) {
                isOnline = currentlyOnline
                if (isOnline) {
                    showNoInternetDialog = false
                    if (localWebView?.url == null || localWebView?.url == "about:blank") {
                        isLoading = true // Start loading when retrying
                        localWebView?.loadUrl(URL_TO_LOAD)
                    }
                } else {
                    showNoInternetDialog = true
                }
            }
            delay(2000)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            isLoading = false // Page finished loading
                        }

                        // You might also want to handle errors and hide the loader
                        override fun onReceivedError(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?,
                            error: android.webkit.WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            isLoading = false // Stop loading on error
                            // Optionally, show an error message or retry logic
                        }
                    }
                    webChromeClient = WebChromeClient() // Keep your WebChromeClient
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = System.getProperty("http.agent")
                    if (isOnline) {
                        loadUrl(URL_TO_LOAD)
                    } else {
                        isLoading = false // Not loading if offline initially
                    }
                    localWebView = this
                    onWebViewReady(this)
                }
            },
            update = { wv ->
                if (isOnline && (wv.url == null || wv.url == "about:blank")) {
                    isLoading = true // Start loading when retrying in update
                    wv.loadUrl(URL_TO_LOAD)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoading && isOnline) { // Only show loader if online and actually loading
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (showNoInternetDialog) {
            NoInternetDialog(onDismiss = {
                showNoInternetDialog = false
                if (isInternetAvailable(context) && (localWebView?.url == null || localWebView?.url == "about:blank")) {
                    isLoading = true
                    localWebView?.loadUrl(URL_TO_LOAD)
                }
            })
        }
    }

}

@Composable
fun NoInternetDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("No Internet Connection") },
        text = { Text("Please check your internet connection and try again.") },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK")
            }
        }
    )
}

fun isInternetAvailable(context: Context): Boolean {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return false
    val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
    return when {
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
        activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
        else -> false
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    RoyalmatrimonyTheme {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("WebView Preview (Functionality limited)")
        }
    }
}