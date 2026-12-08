package cn.gdeiassistant.network.mock

import cn.gdeiassistant.data.LostFoundRepository
import com.google.gson.JsonParser
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockCommunityPagingTest {

    private fun get(path: String) = Request.Builder().url("http://localhost$path").get().build()

    private fun count(json: String): Int =
        JsonParser.parseString(json).asJsonObject.getAsJsonArray("data").size()

    @Test
    fun lostFoundListHonoursStartAndPageSizeAndEndsWithEmptyPage() {
        for (kind in listOf("lostitem", "founditem")) {
            var start = 0
            var total = 0
            var pages = 0
            while (true) {
                val size = count(MockCommunityProvider.mockLostFoundItemList(get("/api/lostandfound/$kind/start/$start")))
                assertTrue("page larger than PAGE_SIZE", size <= LostFoundRepository.PAGE_SIZE)
                if (size == 0) break
                total += size
                start += size
                assertTrue("paging never ends", ++pages < 1000)
            }
            val expected = MockCommunityProvider.mockLostFoundItems.count {
                it.lostType == (if (kind == "founditem") 1 else 0) && it.state == 0
            }
            assertEquals(expected, total)
        }
    }

    @Test
    fun secretListHonoursStartAndSize() {
        val all = MockCommunityProvider.mockSecretPosts.count { it.state != 2 }
        assertEquals(1, count(MockCommunityProvider.mockSecretPostList(get("/api/secret/info/start/0/size/1"))))
        assertEquals(
            minOf(1, maxOf(all - 1, 0)),
            count(MockCommunityProvider.mockSecretPostList(get("/api/secret/info/start/1/size/1")))
        )
        assertEquals(0, count(MockCommunityProvider.mockSecretPostList(get("/api/secret/info/start/$all/size/20"))))
    }
}
