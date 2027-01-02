package vn.pocketpi.lab

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files

/** Metadata of the active network visible to Android, not a LAN scan. */
object PocketNetwork {
    fun snapshot(context: Context): JSONObject {
        val data = obj("source" to "Android ConnectivityManager",
            "capturedAtMs" to System.currentTimeMillis(), "connected" to false,
            "transport" to JSONArray(), "interface" to JSONObject.NULL,
            "addresses" to JSONArray(), "dns" to JSONArray(), "routes" to JSONArray(),
            "validated" to JSONObject.NULL, "metered" to JSONObject.NULL,
            "note" to "Active network only. Android/PRoot may restrict raw sockets, neighbor tables and device discovery. This is not a list of LAN devices.")
        return try {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val active = manager.activeNetwork ?: return data.put("status", "no_active_network")
            val caps = manager.getNetworkCapabilities(active)
            val link = manager.getLinkProperties(active)
            if (manager.activeNetwork != active) return data.put("status", "network_changed")
            val transports = listOf(NetworkCapabilities.TRANSPORT_WIFI to "wifi",
                NetworkCapabilities.TRANSPORT_CELLULAR to "cellular",
                NetworkCapabilities.TRANSPORT_VPN to "vpn",
                NetworkCapabilities.TRANSPORT_ETHERNET to "ethernet",
                NetworkCapabilities.TRANSPORT_BLUETOOTH to "bluetooth")
            data.put("connected", true)
            if (caps != null) {
                data.put("transport", JSONArray(transports.filter { caps.hasTransport(it.first) }.map { it.second }))
                data.put("validated", caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                data.put("metered", !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
            }
            if (link != null) {
                data.put("interface", link.interfaceName ?: JSONObject.NULL)
                data.put("addresses", JSONArray(link.linkAddresses.map {
                    obj("address" to (it.address.hostAddress ?: ""), "prefixLength" to it.prefixLength)
                }))
                data.put("dns", JSONArray(link.dnsServers.mapNotNull { it.hostAddress }))
                data.put("routes", JSONArray(link.routes.map {
                    obj("destination" to it.destination.toString(),
                        // Không dùng hasGateway(): chỉ có chính thức từ Android 10.
                        "gateway" to (it.gateway?.takeUnless { g -> g.isAnyLocalAddress }?.hostAddress ?: JSONObject.NULL),
                        "default" to it.isDefaultRoute)
                }))
            }
            data.put("status", if (caps != null && link != null) "ok" else "partial")
        } catch (_: SecurityException) {
            data.put("status", "permission_denied")
        } catch (_: RuntimeException) {
            data.put("status", "unavailable")
        }
    }
}

val Core.shareNetwork get()=prefs.getBoolean("shareNetwork",false)
fun Core.snapshotFile()=File(root,"tmp/pocket-network.json")
fun Core.clearNetworkSnapshot(){
 val f=snapshotFile()
 if(f.parentFile!!.canonicalFile==f.parentFile!!.absoluteFile)
  Files.deleteIfExists(f.toPath())
}
fun Core.writeNetworkSnapshot(data:JSONObject){
 val f=snapshotFile();require(f.parentFile!!.canonicalFile==f.parentFile!!.absoluteFile)
 val t=File.createTempFile("net-",".json",f.parentFile)
 try{t.writeText(data.toString());check(t.renameTo(f))}finally{t.delete()}
}
fun Core.showNetwork()=emit("network",PocketNetwork.snapshot(this).put("shareNetwork",shareNetwork))
fun Core.networkAccess(enable:Boolean){
 val apply={
  retire()
  if(!enable)clearNetworkSnapshot()
  prefs.edit().putBoolean("shareNetwork",enable).apply()
  showNetwork()
 }
 if(enable&&!shareNetwork)confirm("Cho Pi đọc thông tin mạng?","Pi có thể đọc IP, DNS, gateway và loại mạng. Nếu dùng công cụ, thông tin có thể được gửi tới nhà cung cấp AI. Không đọc dữ liệu này nếu không cần.",apply) else apply()
}
