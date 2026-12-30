package com.yunx.app.util

import com.yunx.app.data.gopeed.GopeedPlatform
import com.yunx.app.data.network.SystemProxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/** [macOS 移植] 平台层用例。前半是纯解析，任何系统都能跑；后半只在 Mac 真机上执行。 */
class MacPortTest {

    @Test
    fun scutilPrefersHttpsProxy() {
        val text = """
            <dictionary> {
              ExceptionsList : <array> {
                0 : 127.0.0.1
                1 : localhost
              }
              HTTPEnable : 1
              HTTPPort : 7890
              HTTPProxy : 127.0.0.1
              HTTPSEnable : 1
              HTTPSPort : 7891
              HTTPSProxy : 127.0.0.2
              ProxyAutoConfigEnable : 0
              SOCKSEnable : 1
              SOCKSPort : 7892
              SOCKSProxy : 127.0.0.3
            }
        """.trimIndent()
        assertEquals(SystemProxy.Inspect.Proxy("127.0.0.2", 7891), SystemProxy.parseScutil(text))
    }

    @Test
    fun scutilWithoutProxyIsDirect() {
        val text = "<dictionary> {\n  ExceptionsList : <array> {\n    0 : *.local\n  }\n  FTPPassive : 1\n}"
        assertEquals(SystemProxy.Inspect.Direct, SystemProxy.parseScutil(text))
        assertEquals(SystemProxy.Inspect.Direct, SystemProxy.parseScutil(""))
    }

    @Test
    fun scutilSocksOnlyIsDirectAndPacIsUnsupported() {
        assertEquals(
            SystemProxy.Inspect.Direct,
            SystemProxy.parseScutil("  SOCKSEnable : 1\n  SOCKSPort : 7890\n  SOCKSProxy : 127.0.0.1")
        )
        assertEquals(
            SystemProxy.Inspect.PacUnsupported,
            SystemProxy.parseScutil("  ProxyAutoConfigEnable : 1\n  ProxyAutoConfigURLString : http://127.0.0.1/proxy.pac")
        )
    }

    @Test
    fun gopeedKernelNameOnAppleSilicon() {
        val platform = GopeedPlatform.detect("Mac OS X", "aarch64")
        assertEquals("gopeed-web-v1.9.3-macos-arm64.zip", platform.archiveName("v1.9.3"))
        assertEquals("gopeed", platform.executableName)
    }

    @Test
    fun macHardwareUuidIsStable() {
        assumeTrue(Platform.isMac)
        val first = Platform.macHardwareUuid()
        assertNotNull(first)
        assertFalse(first!!.isBlank())
        assertEquals(first, Platform.macHardwareUuid())
    }
}
