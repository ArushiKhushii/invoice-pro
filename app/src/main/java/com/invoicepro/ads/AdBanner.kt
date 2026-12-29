package com.invoicepro.ads

import android.content.Context
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.google.ads.mediation.admob.AdMobAdapter
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object AdMobManager {
    @Volatile
    private var initialized = false
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                initialized = true
                val appContext = context.applicationContext
                initScope.launch {
                    runCatching {
                        MobileAds.initialize(appContext)
                    }
                }
            }
        }
    }
}

/**
 * Adaptive Google AdMob banner ad using configurable resource IDs (official Google test IDs in dev).
 * Respects user privacy consent preference (npa=1 when non-personalized).
 * Kept strictly away from invoice creation and PDF sharing screens.
 */
@Composable
fun AdaptiveBannerAd(
    adUnitResId: Int,
    personalizedAds: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "adaptive_banner_ad",
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val adWidthDp = (configuration.screenWidthDp - 32).coerceAtLeast(300)
    val adUnitId = stringResource(id = adUnitResId)

    val adView = remember(adUnitId, adWidthDp) {
        runCatching {
            AdMobManager.initialize(context)
            AdView(context).apply {
                this.adUnitId = adUnitId
                setAdSize(
                    AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
                )
            }
        }.getOrNull()
    }

    DisposableEffect(adView, personalizedAds) {
        adView?.let { view ->
            runCatching {
                val requestBuilder = AdRequest.Builder()
                if (!personalizedAds) {
                    val extras = Bundle().apply { putString("npa", "1") }
                    requestBuilder.addNetworkExtrasBundle(AdMobAdapter::class.java, extras)
                }
                view.loadAd(requestBuilder.build())
            }
        }
        onDispose {
            runCatching { adView?.destroy() }
        }
    }

    if (adView != null) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag(testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.ad_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.Start)
                    .padding(start = 4.dp, bottom = 2.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(factory = { adView })
            }
        }
    }
}
