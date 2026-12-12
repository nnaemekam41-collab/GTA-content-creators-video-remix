package com.example.data

import android.util.Xml
import com.example.model.ContentCategory
import com.example.model.IntelItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class GtaIntelRepository {
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .build()

  private data class YouTubeChannelFeed(
    val channelId: String,
    val label: String,
    val category: ContentCategory,
  )

  private val channelFeeds =
    listOf(
      YouTubeChannelFeed("UC6VcWC1stZbo516m14x3v6A", "Rockstar Games", ContentCategory.YOUTUBE),
      YouTubeChannelFeed("UCu22Pli35l9y9d1_00W6Ymw", "GTA Series Videos", ContentCategory.YOUTUBE),
      YouTubeChannelFeed("UCS0dC4iY4H_9m4P6-8lX30Q", "TGG GTA Guides", ContentCategory.STRATEGY),
    )

  suspend fun loadIntelFeed(): List<IntelItem> = withContext(Dispatchers.IO) {
    val liveVideos =
      coroutineScope {
        channelFeeds.map { feed ->
          async { fetchYouTubeRssFeed(feed) }
        }.awaitAll().flatten()
      }

    val curated = curatedIntelItems()
    // Interleave curated intelligence & live YouTube videos cleanly
    (curated + liveVideos).distinctBy { it.guideKey }
  }

  private fun fetchYouTubeRssFeed(feed: YouTubeChannelFeed): List<IntelItem> {
    return try {
      val url = "https://www.youtube.com/feeds/videos.xml?channel_id=${feed.channelId}"
      val request = Request.Builder().url(url).header("User-Agent", "ViceStudioAndroid/1.0").build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return emptyList()
        val xml = response.body?.string() ?: return emptyList()
        parseYouTubeAtomFeed(xml, feed)
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun parseYouTubeAtomFeed(xml: String, feed: YouTubeChannelFeed): List<IntelItem> {
    val items = mutableListOf<IntelItem>()
    val parser = Xml.newPullParser()
    parser.setInput(StringReader(xml))

    var inEntry = false
    var currentTag = ""
    var videoId = ""
    var title = ""
    var published = ""
    var description = ""
    var linkUrl = ""
    var thumbUrl = ""

    var eventType = parser.eventType
    while (eventType != XmlPullParser.END_DOCUMENT && items.size < 5) {
      when (eventType) {
        XmlPullParser.START_TAG -> {
          currentTag = parser.name ?: ""
          if (currentTag == "entry") {
            inEntry = true
            videoId = ""
            title = ""
            published = ""
            description = ""
            linkUrl = ""
            thumbUrl = ""
          } else if (inEntry) {
            when (currentTag) {
              "link" -> {
                val href = parser.getAttributeValue(null, "href")
                if (!href.isNullOrBlank()) linkUrl = href
              }
              "thumbnail" -> {
                val url = parser.getAttributeValue(null, "url")
                if (!url.isNullOrBlank()) thumbUrl = url
              }
            }
          }
        }
        XmlPullParser.TEXT -> {
          if (inEntry) {
            val text = parser.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
              when (currentTag) {
                "videoId" -> videoId = text
                "title" -> if (title.isEmpty()) title = text
                "published" -> published = text.take(10)
                "description" -> if (description.isEmpty()) description = text
              }
            }
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "entry" && inEntry) {
            inEntry = false
            if (title.isNotBlank() && videoId.isNotBlank()) {
              val resolvedUrl =
                linkUrl.ifBlank { "https://www.youtube.com/watch?v=$videoId" }
              val resolvedThumb =
                thumbUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
              val cleanDesc =
                description
                  .replace(Regex("\\s+"), " ")
                  .trim()
                  .take(240)
                  .ifBlank { "Watch the latest ${feed.label} upload and remix clips for Shorts & Reels." }
              items.add(
                IntelItem(
                  guideKey = "yt_$videoId",
                  title = title.take(150),
                  category = feed.category,
                  sourceName = feed.label,
                  publishedLabel = published.ifBlank { "Live Feed" },
                  summary = cleanDesc,
                  fullNotes = listOf(
                    "Source Channel: ${feed.label}",
                    "Clip Hook Idea: Cut the first 3 seconds of gameplay reveal and layer a fast voiceover reaction.",
                    "Export Tip: Use 9:16 + Mask Cover to strip any bottom YouTube subtitles before reposting to TikTok & IG Reels.",
                  ),
                  suggestedHook = title.take(70),
                  suggestedHashtags = "#GTA #GTAOnline #GTAVI #GTAShorts #GamingReels",
                  videoUrl = resolvedUrl,
                  thumbnailUrl = resolvedThumb,
                  isLiveFeed = true,
                )
              )
            }
          }
          currentTag = ""
        }
      }
      eventType = parser.next()
    }
    return items
  }

  private fun curatedIntelItems(): List<IntelItem> =
    listOf(
      IntelItem(
        guideKey = "update_weekly_salvage_2x",
        title = "Weekly Update: 2x Salvage Yard Robberies & HSW Time Trial",
        category = ContentCategory.UPDATE,
        sourceName = "GTA Weekly Wire",
        publishedLabel = "This Week",
        summary =
          "Double GTA$ & RP on Salvage Yard vehicle robberies, 40% off Auto Shop upgrades, and the Pacific Bluffs HSW Time Trial ($250K payout).",
        fullNotes = listOf(
          "1. Claim the Podium Vehicle & LS Car Meet Prize Ride (Place Top 3 for 2 days).",
          "2. Run The McTony Robbery & Duggan Robbery first — double payout yields up to $840K per run.",
          "3. Complete the HSW Time Trial in under 02:38 using the Hakuchou Drag for an instant $250K.",
          "4. Shorts Angle: Show the exact shortcut jump at Pacific Bluffs in a 22-second 9:16 clip with voiceover.",
        ),
        suggestedHook = "FASTEST $1M THIS WEEK IN GTA ONLINE",
        suggestedHashtags = "#GTAOnline #GTAUpdate #GTAMoneyGuide #Shorts #Reels",
        videoUrl = "https://www.youtube.com/results?search_query=GTA+Online+Weekly+Update+2x+Money",
      ),
      IntelItem(
        guideKey = "leak_leonida_keys_bridge",
        title = "GTA VI Leak Breakdown: Leonida Keys Causeway & Dynamic Weather",
        category = ContentCategory.LEAK,
        sourceName = "Vice Recon Desk",
        publishedLabel = "Trending Leak",
        summary =
          "Frame-by-frame analysis of the Leonida Keys Overseas Highway, volumetric hurricane cloud layers, and dual-protagonist weapon wheel carry limits.",
        fullNotes = listOf(
          "1. Map Scale: Leonida Keys stretches south of Vice Beach with destructible bridge guardrails and dockside airboat spawns.",
          "2. Inventory System: Long rifles sling visibly on character backs; duffel bags expand trunk storage.",
          "3. AI Traffic: Police units coordinate roadblocks using spike strips and tactical perimeter drones.",
          "4. Creator Remix Tip: Zoom 115% on skyline landmarks, mute background music, and record a 30s breakdown voiceover.",
        ),
        suggestedHook = "5 DETAILS YOU MISSED IN THE GTA 6 LEAK",
        suggestedHashtags = "#GTAVI #GTA6 #ViceCity #GTALeaks #GamingTikTok",
        videoUrl = "https://www.youtube.com/results?search_query=GTA+6+Leonida+Map+Breakdown",
      ),
      IntelItem(
        guideKey = "strategy_cayo_solo_elite",
        title = "Cayo Perico Solo Elite Route (Under 7:30, Zero Alerts)",
        category = ContentCategory.STRATEGY,
        sourceName = "Heist Tactics Lab",
        publishedLabel = "Strategy Guide",
        summary =
          "Updated Kosatka Drainage Tunnel route after guard vision cone patches: grab Secondary Loot at North Dock first, then Compound Office safe.",
        fullNotes = listOf(
          "1. Approach: Kosatka -> Drainage Tunnel; Exit -> Main Dock or Swim South-West off the cliff.",
          "2. Guard Bypass: Wait 3 seconds at the courtyard arch so the Juggernaut clears the stairwell.",
          "3. Elite Bonus: Zero quick restarts, full loot bag, and under 15:00 adds +$100K pure profit.",
          "4. Reel Format: Split screen your pathing arrows or export 4:5 for IG Feed carousels.",
        ),
        suggestedHook = "SOLO CAYO PERICO IN 7 MINUTES (NO ALERTS)",
        suggestedHashtags = "#CayoPerico #GTAOnline #GTAGuide #HeistStrategy #Gaming",
        videoUrl = "https://www.youtube.com/results?search_query=Cayo+Perico+Solo+Elite+Guide+2026",
      ),
      IntelItem(
        guideKey = "strategy_passive_income_loop",
        title = "$1.8M/Hour Passive Empire Loop: Nightclub + Acid Lab + Bunker",
        category = ContentCategory.STRATEGY,
        sourceName = "Empire Meta",
        publishedLabel = "Money Meta",
        summary =
          "Zero-raid AFK & active rotation linking Acid Lab boosts, Nightclub 5-technician warehouse, and single-resupply Bunker sell missions.",
        fullNotes = listOf(
          "1. Assign Nightclub techs to South American Imports, Cargo, Pharma, Sporting Goods, and Cash.",
          "2. Boost Acid Lab daily via Mutt and always sell in a 20+ player lobby with Ghost Organization (+50% high-demand bonus).",
          "3. Keep Bunker at 1 bar of supplies for a guaranteed 1-vehicle Phantom Wedge or Insurgent delivery.",
        ),
        suggestedHook = "BEST SOLO MONEY LOOP IN GTA ONLINE",
        suggestedHashtags = "#GTAMoney #AcidLab #Nightclub #GTAOnlineTips #TikTokGaming",
        videoUrl = "https://www.youtube.com/results?search_query=GTA+Online+Passive+Income+Loop+Guide",
      ),
      IntelItem(
        guideKey = "leak_police_dispatch_dlc",
        title = "Data-Mine Alert: New Vigilante Dispatch Missions & Cop Cruisers",
        category = ContentCategory.LEAK,
        sourceName = "Tez Intel Archive",
        publishedLabel = "Data Mine",
        summary =
          "Hidden tunable strings point to 4 new unmarked cruiser variants, undercover street stings, and custom siren livery slots.",
        fullNotes = listOf(
          "1. Tunables reference 'POLICE_STING_01' through '04' triggered via Vincent's Dispatch Work.",
          "2. Unmarked Buffalo STX Police Cruiser spotted in background asset metadata.",
          "3. Remix Tip: Use Mask Cover to remove leak screenshot watermarks and overlay your own handle.",
        ),
        suggestedHook = "NEW POLICE DLC CARS LEAKED IN FILES",
        suggestedHashtags = "#GTADLC #GTALeak #VincentDispatch #GTAShorts #Reels",
        videoUrl = "https://www.youtube.com/results?search_query=GTA+Online+Police+Dispatch+DLC+Leaks",
      ),
      IntelItem(
        guideKey = "yt_creator_remix_pack",
        title = "YouTube Shorts Viral Formula: Pacing & Safe-Zone Framing for GTA",
        category = ContentCategory.YOUTUBE,
        sourceName = "Creator Playbook",
        publishedLabel = "Creator Guide",
        summary =
          "How top GTA Shorts & TikTok channels hit 75%+ retention: 1.5s visual hook, clean caption removal, and punchy voiceover remixing.",
        fullNotes = listOf(
          "1. Strip burned-in competitor captions or watermarks with Clean Crop or Mask Cover.",
          "2. Keep hook text inside the top 20% safe zone above TikTok/Reels right-hand action buttons.",
          "3. Drop original game SFX to 25-35% and boost voiceover commentary to 95% for crisp mobile playback.",
        ),
        suggestedHook = "WHY YOUR GTA SHORTS STOP AT 500 VIEWS",
        suggestedHashtags = "#YouTubeShorts #TikTokTips #IGReels #GTACreator #GamingShorts",
        videoUrl = "https://www.youtube.com/results?search_query=GTA+Shorts+Editing+Guide",
      ),
    )
}
