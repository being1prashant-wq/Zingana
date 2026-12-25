package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetDatabase
import com.example.data.local.WidgetRepository
import com.example.domain.CropTransform
import com.example.domain.ImageCropEngine
import com.example.domain.InstalledAppsHelper
import com.example.domain.SupportedAppFunctions
import com.example.domain.WidgetAspectPresets
import com.example.domain.WidgetClickActionType
import com.example.widget.PhotoAppWidgetProvider
import com.example.widget.ResolvedActionResult
import com.example.widget.WidgetActionExecutor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InvisiblePhotoWidgetTest {

    @Test
    fun `all 11 preset ratios and custom ratios preserve exact aspect proportions without distortion`() {
        assertEquals(11, WidgetAspectPresets.all.size)

        val imgW = 1600
        val imgH = 1200

        WidgetAspectPresets.all.forEach { preset ->
            val rect = ImageCropEngine.computeCropRect(
                imageWidth = imgW,
                imageHeight = imgH,
                targetAspectRatio = preset.ratio,
                transform = CropTransform(scale = 1.5f, normOffsetX = 0.25f, normOffsetY = -0.25f),
            )
            assertTrue("Left >= 0 for ${preset.label}", rect.left >= 0)
            assertTrue("Top >= 0 for ${preset.label}", rect.top >= 0)
            assertTrue("Right <= imgW for ${preset.label}", rect.left + rect.width <= imgW)
            assertTrue("Bottom <= imgH for ${preset.label}", rect.top + rect.height <= imgH)

            val actualRatio = rect.width.toFloat() / rect.height.toFloat()
            assertTrue(
                "Expected ratio ${preset.ratio} for ${preset.label}, got $actualRatio",
                abs(actualRatio - preset.ratio) < 0.03f,
            )
        }
    }

    @Test
    fun `bitmap corner clipping differs independently for 0dp sharp vs 32dp rounded on API 36`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceFile = File(context.cacheDir, "corner_test.png")
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        FileOutputStream(sourceFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val sharp = ImageCropEngine.loadBitmapForWidget(
            context = context,
            croppedPath = sourceFile.absolutePath,
            cornerRadiusDp = 0,
            widgetWidthDp = 160,
            widgetHeightDp = 160,
        )!!
        val heavy = ImageCropEngine.loadBitmapForWidget(
            context = context,
            croppedPath = sourceFile.absolutePath,
            cornerRadiusDp = 32,
            widgetWidthDp = 160,
            widgetHeightDp = 160,
        )!!

        // Top-left corner pixel must be opaque for 0dp and transparent for 32dp
        assertEquals(255, Color.alpha(sharp.getPixel(1, 1)))
        assertEquals(0, Color.alpha(heavy.getPixel(1, 1)))
        // Center pixel must remain opaque for both
        assertEquals(255, Color.alpha(heavy.getPixel(200, 200)))

        sharp.recycle()
        heavy.recycle()
    }

    @Test
    fun `unique PendingIntents are created per widget and cleared for No Action`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val w1 = WidgetConfigEntity(
            id = 1L,
            appWidgetId = 10,
            customName = "My Music",
            sourceImagePath = "/s1",
            croppedImagePath = "/c1",
            clickActionType = WidgetClickActionType.OPEN_WEBSITE.storageValue,
            clickTargetData = "https://open.spotify.com",
        )
        val w2 = WidgetConfigEntity(
            id = 2L,
            appWidgetId = 20,
            customName = "Camera",
            sourceImagePath = "/s2",
            croppedImagePath = "/c2",
            clickActionType = WidgetClickActionType.OPEN_FUNCTION.storageValue,
            clickTargetData = SupportedAppFunctions.CAMERA_PHOTO,
        )
        val wNone = WidgetConfigEntity(
            id = 3L,
            appWidgetId = 30,
            customName = "Memories",
            sourceImagePath = "/s3",
            croppedImagePath = "/c3",
            clickActionType = WidgetClickActionType.NONE.storageValue,
        )

        val pi1 = WidgetActionExecutor.buildUniquePendingIntent(context, 10, w1)
        val pi2 = WidgetActionExecutor.buildUniquePendingIntent(context, 20, w2)
        val piNone = WidgetActionExecutor.buildUniquePendingIntent(context, 30, wNone)

        assertNotNull(pi1)
        assertNotNull(pi2)
        assertNotEquals(pi1, pi2)
        assertNull(piNone)
    }

    @Test
    fun `resolveIntent handles website normalization, missing app error, and deep link shortcuts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals("https://example.com", InstalledAppsHelper.normalizeWebsiteUrl("example.com"))
        assertNull(InstalledAppsHelper.normalizeWebsiteUrl("   "))

        val webConfig = WidgetConfigEntity(
            id = 1L,
            appWidgetId = 5,
            sourceImagePath = "/s",
            croppedImagePath = "/c",
            clickActionType = WidgetClickActionType.OPEN_WEBSITE.storageValue,
            clickTargetData = "example.com/docs",
        )
        val webResult = WidgetActionExecutor.resolveIntent(context, webConfig)
        assertTrue(webResult is ResolvedActionResult.Ready)
        assertEquals(
            "https://example.com/docs",
            (webResult as ResolvedActionResult.Ready).intent.data.toString(),
        )

        val missingAppConfig = WidgetConfigEntity(
            id = 2L,
            appWidgetId = 6,
            sourceImagePath = "/s",
            croppedImagePath = "/c",
            clickActionType = WidgetClickActionType.OPEN_APP.storageValue,
            clickTargetPackage = "com.nonexistent.missingapp",
        )
        val missingResult = WidgetActionExecutor.resolveIntent(context, missingAppConfig)
        assertTrue(missingResult is ResolvedActionResult.Error)
        assertEquals(R.string.error_app_unavailable, (missingResult as ResolvedActionResult.Error).messageResId)

        val noneConfig = WidgetConfigEntity(
            id = 3L,
            appWidgetId = 7,
            sourceImagePath = "/s",
            croppedImagePath = "/c",
            clickActionType = WidgetClickActionType.NONE.storageValue,
        )
        assertTrue(WidgetActionExecutor.resolveIntent(context, noneConfig) is ResolvedActionResult.NoAction)
    }

    @Test
    fun `Room MIGRATION_1_2 preserves existing widgets with safe defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `widget_configs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `appWidgetId` INTEGER,
                        `sourceImagePath` TEXT NOT NULL,
                        `croppedImagePath` TEXT NOT NULL,
                        `gridCols` INTEGER NOT NULL,
                        `gridRows` INTEGER NOT NULL,
                        `isFreeform` INTEGER NOT NULL,
                        `freeformAspectRatio` REAL NOT NULL,
                        `cropScale` REAL NOT NULL,
                        `cropOffsetX` REAL NOT NULL,
                        `cropOffsetY` REAL NOT NULL,
                        `cornerRadiusDp` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO widget_configs (
                        appWidgetId, sourceImagePath, croppedImagePath,
                        gridCols, gridRows, isFreeform, freeformAspectRatio,
                        cropScale, cropOffsetX, cropOffsetY, cornerRadiusDp,
                        createdAt, updatedAt
                    ) VALUES (77, '/src.png', '/crop.png', 2, 2, 0, 1.0, 1.0, 0.0, 0.0, 18, 100, 100)
                    """.trimIndent(),
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build(),
        )
        helper.writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, WidgetDatabase::class.java, dbName)
            .addMigrations(WidgetDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val loaded = migratedDb.widgetDao().getByAppWidgetId(77)
            assertNotNull(loaded)
            assertEquals(18, loaded!!.cornerRadiusDp)
            assertEquals("", loaded.customName)
            assertEquals(WidgetClickActionType.NONE, loaded.resolvedActionType)
        }
        migratedDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `multiple widgets maintain completely independent names, corner radii, and click actions`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WidgetDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = WidgetRepository(context, db.widgetDao())

        val widgetsDir = ImageCropEngine.widgetsDir(context)
        val src1 = File(widgetsDir, "s1.png").apply { writeText("img1") }
        val crp1 = File(widgetsDir, "c1.png").apply { writeText("crop1") }
        val src2 = File(widgetsDir, "s2.png").apply { writeText("img2") }
        val crp2 = File(widgetsDir, "c2.png").apply { writeText("crop2") }

        val id1 = repo.saveWidget(
            WidgetConfigEntity(
                appWidgetId = 101,
                customName = "My Music",
                sourceImagePath = src1.absolutePath,
                croppedImagePath = crp1.absolutePath,
                gridCols = 2,
                gridRows = 2,
                cornerRadiusDp = 0,
                clickActionType = WidgetClickActionType.OPEN_APP.storageValue,
                clickTargetPackage = "com.spotify.music",
                clickTargetLabel = "Spotify",
            ),
        )
        val id2 = repo.saveWidget(
            WidgetConfigEntity(
                appWidgetId = 202,
                customName = "Memories",
                sourceImagePath = src2.absolutePath,
                croppedImagePath = crp2.absolutePath,
                gridCols = 2,
                gridRows = 3,
                cornerRadiusDp = 28,
                clickActionType = WidgetClickActionType.NONE.storageValue,
            ),
        )

        val loaded1 = repo.getWidgetById(id1)!!
        repo.saveWidget(loaded1.copy(customName = "Favourite", cornerRadiusDp = 16))

        val check1 = repo.getWidgetByAppWidgetId(101)!!
        val check2 = repo.getWidgetByAppWidgetId(202)!!
        assertEquals("Favourite", check1.customName)
        assertEquals(16, check1.cornerRadiusDp)
        assertEquals("Memories", check2.customName)
        assertEquals(28, check2.cornerRadiusDp)
        assertEquals(WidgetClickActionType.NONE, check2.resolvedActionType)

        repo.deleteWidget(check1)
        assertNull(repo.getWidgetById(id1))
        assertNotNull(repo.getWidgetById(id2))
        db.close()
    }

    @Test
    fun `RemoteViews widget uses fitCenter with zero text labels and handles missing files gracefully`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appWidgetManager = AppWidgetManager.getInstance(context)

        val shadowManager = Shadows.shadowOf(appWidgetManager)
        val widgetId1 = shadowManager.createWidget(PhotoAppWidgetProvider::class.java, R.layout.widget_photo)
        val widgetId2 = shadowManager.createWidget(PhotoAppWidgetProvider::class.java, R.layout.widget_photo)

        val validFile = File(context.cacheDir, "widget_valid.png")
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        FileOutputStream(validFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val config = WidgetConfigEntity(
            id = 1L,
            appWidgetId = widgetId1,
            customName = "Internal Name Must Not Appear",
            sourceImagePath = validFile.absolutePath,
            croppedImagePath = validFile.absolutePath,
            gridCols = 2,
            gridRows = 2,
            cornerRadiusDp = 24,
            clickActionType = WidgetClickActionType.OPEN_WEBSITE.storageValue,
            clickTargetData = "https://example.com",
        )

        PhotoAppWidgetProvider.pushWidgetRemoteViews(context, appWidgetManager, widgetId1, config)
        val view1 = shadowManager.getViewFor(widgetId1) as FrameLayout
        assertEquals(1, view1.childCount)
        val img1 = view1.getChildAt(0) as ImageView
        assertEquals(ImageView.ScaleType.FIT_CENTER, img1.scaleType)
        assertEquals(View.VISIBLE, img1.visibility)
        assertEquals(0, view1.paddingTop + view1.paddingBottom + view1.paddingLeft + view1.paddingRight)

        PhotoAppWidgetProvider.pushWidgetRemoteViews(context, appWidgetManager, widgetId2, null)
        val view2 = shadowManager.getViewFor(widgetId2) as FrameLayout
        assertEquals(1, view2.childCount)
        assertEquals(View.INVISIBLE, view2.getChildAt(0).visibility)
    }
}
