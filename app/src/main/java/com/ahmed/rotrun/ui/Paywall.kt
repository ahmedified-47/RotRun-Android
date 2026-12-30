package com.ahmed.rotrun.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahmed.rotrun.data.RotRunGraph
import com.ahmed.rotrun.data.SavedState
import com.ahmed.rotrun.logic.CatalogStatus
import com.ahmed.rotrun.logic.OfferQuotes
import com.ahmed.rotrun.logic.PlayCatalog
import com.ahmed.rotrun.logic.Products
import com.ahmed.rotrun.logic.Scoring

@Composable
fun GetAccessPaywall(
    state: SavedState,
    showClose: Boolean,
    showDiscountLink: Boolean,
    onClose: () -> Unit,
    onDiscount: () -> Unit,
    onPurchase: (String) -> Unit,
    onRestore: () -> Unit,
    selected: String,
    onSelect: (String) -> Unit,
    settingsStyle: Boolean = false,
) {
    val chrome = rot()
    var legal by remember { mutableStateOf<String?>(null) }
    LegalDialog(legal) { legal = null }
    LaunchedEffect(Unit) {
        if (RotRunGraph.ready()) RotRunGraph.repo.refreshCatalog()
    }
    Column(Modifier.fillMaxWidth().background(chrome.page).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showClose) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(chrome.inset).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("✕", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
            Spacer(Modifier.weight(1f))
        }
        AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.size(120.dp))
        Text(
            "RotRun Premium",
            color = chrome.ink,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            "Free includes 3 chats with Rot a day. Voice is Premium. Prices come from Google Play.",
            color = chrome.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
        )
        Spacer(Modifier.height(12.dp))
        if (state.premiumActive()) {
            Text("You’re Premium", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Current plan: ${Products.planName(state.productId ?: Products.YEARLY)}", color = chrome.muted)
            Spacer(Modifier.height(8.dp))
        }
        val plans = listOf(Products.YEARLY, Products.MONTHLY, Products.LIFETIME)
        if (!state.lifetime) {
            plans.forEach { id ->
                PlanCard(id, selected == id) { onSelect(id) }
                Spacer(Modifier.height(10.dp))
            }
        }
        if (showDiscountLink) {
            val plans by PlayCatalog.plans.collectAsState()
            val offer = OfferQuotes.screenTwoQuote(plans)
            val yearly = plans[Products.YEARLY]
            val regularMicros = yearly?.renewalMicros ?: yearly?.priceMicros
            val off = if (offer != null && regularMicros != null) Scoring.discountPercent(regularMicros, offer.priceMicros) else 0
            Text(
                if (off > 0) "$off% off your first year" else "See the one-time yearly offer",
                color = chrome.blue,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier.padding(top = 4.dp).clickable(onClick = onDiscount),
            )
        }
        if (!state.lifetime) {
            val title = when {
                settingsStyle && state.premiumActive() && state.productId == selected -> "Current Plan"
                settingsStyle && state.premiumActive() -> "Change Plan"
                settingsStyle -> "Subscribe"
                selected == Products.MONTHLY -> "Unlock monthly"
                selected == Products.LIFETIME -> "Unlock lifetime"
                else -> "Unlock yearly"
            }
            val locked = settingsStyle && state.premiumActive() && state.productId == selected
            PrimaryButton(title, enabled = !locked) { if (!locked) onPurchase(selected) }
        }
        Text(
            "Restore Purchases",
            color = rot().blue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 14.dp).clickable(onClick = onRestore),
        )
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Terms of Use", color = chrome.blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { legal = "terms" })
            Text("Privacy Policy", color = chrome.blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { legal = "privacy" })
        }
        if (settingsStyle) {
            Text(
                "Subscriptions auto-renew unless canceled at least 24 hours before the end of the current period. You can cancel or change plans in Manage Subscription.",
                color = chrome.muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun OneTimeOffer(
    onRedeem: () -> Unit,
    onOther: () -> Unit,
    showClose: Boolean,
    onClose: () -> Unit,
) {
    val chrome = rot()
    var legal by remember { mutableStateOf<String?>(null) }
    LegalDialog(legal) { legal = null }
    LaunchedEffect(Unit) {
        if (RotRunGraph.ready()) RotRunGraph.repo.refreshCatalog()
    }
    Column(Modifier.fillMaxWidth().background(chrome.page).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showClose) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFE5E5EA)).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("✕", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
        }
        val catalogStatus by PlayCatalog.status.collectAsState()
        val plans by PlayCatalog.plans.collectAsState()
        val offer = OfferQuotes.screenTwoQuote(plans)
        val regularMicros = offer?.regularMicros ?: offer?.renewalMicros
        val off = if (offer != null && regularMicros != null) Scoring.discountPercent(regularMicros, offer.priceMicros) else 0
        val strike = offer?.regularFormatted?.takeIf { regular ->
            offer.regularMicros != null && offer.regularMicros != offer.priceMicros && regular != offer.formattedPrice
        }
        Text(
            "A one-time yearly offer",
            color = chrome.ink,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 8.dp, end = 8.dp),
        )
        Text(
            "This offer shows once. Prices come from Google Play.",
            color = chrome.muted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
        )
        Spacer(Modifier.height(16.dp))
        if (strike != null) {
            Text(
                strike,
                color = chrome.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                textDecoration = TextDecoration.LineThrough,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            when {
                offer != null -> offer.formattedPrice
                catalogStatus == CatalogStatus.Loading -> "Loading price…"
                else -> "Loading price…"
            },
            color = chrome.ink,
            fontWeight = FontWeight.Bold,
            fontSize = if (offer != null) 34.sp else 18.sp,
            lineHeight = if (offer != null) 40.sp else 24.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (offer?.renewalFormatted != null) {
            Text(
                "then ${offer.renewalFormatted}${Products.periodLabel(Products.YEARLY70)}",
                color = chrome.muted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (off > 0) Text(
            "$off% OFF",
            color = Color.White,
            fontWeight = FontWeight.Black,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 12.dp).rotate(-6f).clip(CircleShape).background(Melt.Orange).padding(horizontal = 14.dp, vertical = 6.dp),
        )
        AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.padding(top = 8.dp).size(88.dp))
        Text(
            if (off > 0) "$off% off your first year" else "A one-time yearly offer",
            color = chrome.ink,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            "Pay up front for the first year. Then it renews automatically.",
            color = Melt.Muted,
            textAlign = TextAlign.Center,
            fontSize = 15.sp,
            lineHeight = 21.sp,
            modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
        )
        Column(
            Modifier.padding(top = 16.dp).fillMaxWidth().border(2.dp, Melt.Orange, RoundedCornerShape(18.dp)).padding(16.dp),
        ) {
            Text(
                "YEARLY ONLY",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 11.sp,
                modifier = Modifier.clip(CircleShape).background(Melt.Action).padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Yearly", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(
                        offer?.renewalFormatted?.let { "then $it${Products.periodLabel(Products.YEARLY70)}" } ?: "Prices come from Google Play",
                        color = Melt.Muted,
                        fontSize = 13.sp,
                    )
                }
                Text(offer?.formattedPrice ?: "—", color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Text("Cancel anytime • Money back guarantee", color = Melt.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(8.dp))
        PrimaryButton(
            if (off > 0) "Redeem $off% Off" else "Redeem offer",
            enabled = offer != null,
        ) { if (offer != null) onRedeem() }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Terms of Use", color = chrome.blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { legal = "terms" })
            Text("Privacy Policy", color = chrome.blue, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable { legal = "privacy" })
        }
        Text(
            "See other plans",
            color = Melt.Muted,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp).clickable(onClick = onOther),
        )
    }
}

@Composable
private fun PlanCard(id: String, selected: Boolean, onClick: () -> Unit) {
    val plans by PlayCatalog.plans.collectAsState()
    val quote = plans[id]
    val monthly = plans[Products.MONTHLY]
    val chrome = rot()
    val price = quote?.formattedPrice ?: "Price from Google Play"
    val intro = quote?.renewalFormatted != null && quote.renewalFormatted != quote.formattedPrice
    val period = when {
        quote == null -> ""
        intro && (id == Products.YEARLY || id == Products.YEARLY70) -> " first year"
        else -> Products.periodLabel(id)
    }
    val subtitle = when {
        id == Products.LIFETIME -> "One-time purchase"
        intro -> "then ${quote?.renewalFormatted}${Products.periodLabel(id)}"
        id == Products.MONTHLY -> "Billed every month"
        else -> "Billed yearly"
    }
    val strike = quote?.let { current ->
        current.regularFormatted?.takeIf { regular ->
            intro && current.regularMicros != null && current.regularMicros != current.priceMicros && regular != current.formattedPrice
        }
    }
    val badge = if (id == Products.YEARLY && quote != null && monthly != null) {
        Scoring.savePercent(monthly.priceMicros, quote.priceMicros)
    } else {
        0
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (chrome.dark) chrome.inset else chrome.card)
            .border(if (selected) 2.dp else 0.dp, if (selected) chrome.blue else Color.Transparent, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Products.planName(id), color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            if (badge > 0) {
                Text(
                    "SAVE $badge%",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(start = 8.dp).clip(CircleShape).background(Melt.Orange).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        if (strike != null) {
            Text(
                strike,
                color = chrome.muted,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                textDecoration = TextDecoration.LineThrough,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(price, color = chrome.ink, fontWeight = FontWeight.Bold, fontSize = 28.sp)
            if (period.isNotBlank()) Text(period, color = chrome.muted, fontSize = 15.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        }
        Text(subtitle, color = chrome.muted, fontSize = 13.sp)
    }
}

@Composable
private fun FeatureRow(symbol: String, tint: Color, title: String, body: String, mascot: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (mascot) {
            AnimatedRotMascot(energyLevel = RotEnergyLevel.High, modifier = Modifier.padding(end = 8.dp).size(32.dp))
        } else {
            Text(symbol, color = tint, fontSize = 22.sp, modifier = Modifier.width(32.dp))
        }
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(body, color = Melt.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
fun PrimaryButton(title: String, enabled: Boolean = true, light: Boolean = false, textColor: Color? = null, onClick: () -> Unit) {
    val fill = if (light) Color.White else rot().blue
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(CircleShape)
            .background(fill.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, color = textColor ?: if (light) Melt.Ink else Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, emoji: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Melt.Action.copy(alpha = 0.16f) else Color(0xFFE9E9EB))
            .border(if (selected) 1.5.dp else 0.dp, if (selected) Melt.Action else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emoji != null) {
            Text(emoji, fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
