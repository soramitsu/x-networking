package jp.co.soramitsu.xnetworking.android

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DepBuilder.build(applicationContext)
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen()
                }
            }
        }
    }
}

@Composable
private fun MainScreen() {
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
    ) {
        val assetsInfo = LocalContext.current.assets
        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    try {
                        val drs = assetsInfo.open("qweqwe.txt").bufferedReader().use {
                            Json.decodeFromString<List<String>>(it.readText())
                        }
                        Log.e("foxxx", "r start btn 1")
                        val r = DepBuilder.networkService.getAssetsInfo(drs)
                        Log.e("foxxx", "r = ${r.size}")
                        Log.e("foxxx", "r = ${r}")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (t: Exception) {
                        Log.e("foxxx", "t= ${t.localizedMessage}")
                    }
                }
            },
            content = {
                Text(text = "btn1")
            },
        )
        Spacer(modifier = Modifier.size(8.dp))
        Row {
            val page = rememberTextFieldState(initialText = "1")
            var res by remember { mutableStateOf("") }
            Column(modifier = Modifier.weight(2f)) {
                TextField(state = page)
                Text(text = res)
            }
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    scope.launch {
                        val number = page.text.toString().toLongOrNull()
                        if (number == null) {
                            res = "Enter a page number"
                            return@launch
                        }
                        try {
                            val r = withContext(Dispatchers.IO) {
                                DepBuilder.networkService.getHistorySora(number) { true }
                            } ?: error("History unavailable")
                            Log.e(
                                "foxxx",
                                "r = ${r.endReached} ${r.page} ${r.items.size} ${r.errorMessage}"
                            )
                            res = "${r.endReached}; ${r.page}; ${r.items.size}"
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (t: Exception) {
                            res = t.localizedMessage ?: "Throwable"
                            Log.e("foxxx", "t= ${t.localizedMessage}")
                        }
                    }
                },
                content = {
                    Text(text = "btn2")
                },
            )
        }

        Spacer(modifier = Modifier.size(8.dp))
        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    Log.e("foxxx", "r start btn 3")
                    try {
                        val r = DepBuilder.networkService.getFiat()
//                        val r = DepBuilder.networkService.getApy()
//                        val r = DepBuilder.networkService.getRewards()
                        Log.e("foxxx", "r = $r")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (t: Exception) {
                        Log.e("foxxx", "t = ${t.localizedMessage}")
                    }
                }
            },
            content = {
                Text(text = "btn3")
            },
        )
        Spacer(modifier = Modifier.size(8.dp))
        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    Log.e("foxxx", "r start btn 4")
                    try {
//                        val url = "https://raw.githubusercontent.com/arvifox/arvifoxandroid/develop/felete/mwr/chains.json"
                        val url = "http://www.arvifox.com/soramitsu/chains.json"
                        val r = DepBuilder.soraNetworkClient.createJsonRequest<List<ChainDto>>(url)
                        Log.e("foxxx", "r = $r")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (t: Exception) {
                        Log.e("foxxx", "t = ${t.localizedMessage}")
                    }
                }
            },
            content = {
                Text(text = "btn4")
            },
        )
    }
}

@Serializable
data class ChainDto(
    val disabled: Boolean,
    val chainId: String,
)

@Composable
fun GreetingView(text: String) {
    Text(text = text)
}

@Preview
@Composable
fun DefaultPreview() {
    MyApplicationTheme {
        GreetingView("Hello, Android!")
    }
}
