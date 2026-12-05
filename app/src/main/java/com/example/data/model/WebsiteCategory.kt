package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryEcommerce
import com.example.ui.theme.CategoryFinance
import com.example.ui.theme.CategoryNews
import com.example.ui.theme.CategoryOther
import com.example.ui.theme.CategoryProductivity
import com.example.ui.theme.CategorySearch
import com.example.ui.theme.CategorySocial
import com.example.ui.theme.CategoryTech
import com.example.ui.theme.CategoryVideo

enum class WebsiteCategory(
    val displayName: String,
    val color: Color,
    val icon: ImageVector
) {
    SEARCH("Mesin Pencari", CategorySearch, Icons.Default.Search),
    SOCIAL("Media Sosial", CategorySocial, Icons.Default.Share),
    STREAMING("Video & Hiburan", CategoryVideo, Icons.Default.PlayCircle),
    ECOMMERCE("E-Commerce", CategoryEcommerce, Icons.Default.ShoppingCart),
    TECH_EDUCATION("Teknologi & Edukasi", CategoryTech, Icons.Default.Code),
    NEWS("Berita & Media", CategoryNews, Icons.Default.Newspaper),
    PRODUCTIVITY("Produktivitas", CategoryProductivity, Icons.Default.TaskAlt),
    FINANCE("Keuangan & Bank", CategoryFinance, Icons.Default.Business),
    OTHER("Lainnya", CategoryOther, Icons.Default.HelpOutline);

    companion object {
        fun fromName(name: String?): WebsiteCategory {
            if (name.isNullOrBlank()) return OTHER
            return entries.firstOrNull { 
                it.name.equals(name, ignoreCase = true) || 
                it.displayName.equals(name, ignoreCase = true) 
            } ?: OTHER
        }

        fun categorize(url: String, host: String): WebsiteCategory {
            val combined = "$url $host".lowercase()
            return when {
                combined.contains("google.com/search") || combined.contains("bing.com") ||
                    combined.contains("duckduckgo.com") || combined.contains("yahoo.com/search") -> SEARCH

                combined.contains("instagram.com") || combined.contains("facebook.com") ||
                    combined.contains("twitter.com") || combined.contains("x.com") ||
                    combined.contains("tiktok.com") || combined.contains("threads.net") ||
                    combined.contains("whatsapp.com") || combined.contains("telegram.org") ||
                    combined.contains("t.me") || combined.contains("reddit.com") ||
                    combined.contains("linkedin.com") || combined.contains("discord.com") -> SOCIAL

                combined.contains("youtube.com") || combined.contains("youtu.be") ||
                    combined.contains("netflix.com") || combined.contains("spotify.com") ||
                    combined.contains("twitch.tv") || combined.contains("disneyplus") -> STREAMING

                combined.contains("tokopedia.com") || combined.contains("shopee.co") ||
                    combined.contains("lazada.co") || combined.contains("amazon.com") ||
                    combined.contains("bukalapak.com") || combined.contains("blibli.com") ||
                    combined.contains("ebay.com") || combined.contains("alibaba.com") -> ECOMMERCE

                combined.contains("github.com") || combined.contains("gitlab.com") ||
                    combined.contains("stackoverflow.com") || combined.contains("medium.com") ||
                    combined.contains("dev.to") || combined.contains("android.com") ||
                    combined.contains("kotlinlang.org") || combined.contains("w3schools.com") ||
                    combined.contains("wikipedia.org") || combined.contains("coursera.org") -> TECH_EDUCATION

                combined.contains("kompas.com") || combined.contains("detik.com") ||
                    combined.contains("cnnindonesia.com") || combined.contains("tribunnews.com") ||
                    combined.contains("bbc.com") || combined.contains("nytimes.com") ||
                    combined.contains("tempo.co") || combined.contains("reuters.com") -> NEWS

                combined.contains("docs.google.com") || combined.contains("drive.google.com") ||
                    combined.contains("notion.so") || combined.contains("trello.com") ||
                    combined.contains("jira") || combined.contains("slack.com") ||
                    combined.contains("office.com") || combined.contains("mail.google.com") -> PRODUCTIVITY

                combined.contains("bank") || combined.contains("bca.co") ||
                    combined.contains("mandiri") || combined.contains("paypal.com") ||
                    combined.contains("stripe.com") || combined.contains("binance.com") -> FINANCE

                else -> OTHER
            }
        }
    }
}
