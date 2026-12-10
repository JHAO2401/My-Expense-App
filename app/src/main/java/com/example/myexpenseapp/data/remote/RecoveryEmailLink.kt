package com.example.myexpenseapp.data.remote

import java.net.URI
import java.net.URLDecoder

/** Read the original email URL locally. Never visit its one-use verification URL. */
internal fun recoveryEmailToken(raw: String,projectUrl: String): String {
    require(raw.length<=8192) {"Invalid recovery link."}
    fun query(uri: URI): Map<String,String> {
        val pairs=uri.rawQuery.orEmpty().split('&').filter {it.isNotEmpty()}.map {
            val parts=it.split('=',limit=2)
            URLDecoder.decode(parts[0],"UTF-8") to URLDecoder.decode(parts.getOrElse(1) {""},"UTF-8")
        }
        require(pairs.map {it.first}.distinct().size==pairs.size) {"Invalid recovery link."}
        return pairs.toMap()
    }
    var uri=URI(raw.trim())
    if(uri.scheme=="https" && uri.host in setOf("google.com","www.google.com") && uri.path=="/url") {
        val parameters=query(uri)
        uri=URI(parameters["q"] ?: parameters["url"] ?: error("Invalid recovery link."))
    }
    val project=URI(projectUrl)
    require(uri.scheme=="https" && uri.host.equals(project.host,ignoreCase=true) &&
        uri.userInfo==null && uri.port in listOf(-1,443) && uri.path=="/auth/v1/verify" && uri.fragment==null) {
        "Use the reset link from this app's email."
    }
    val parameters=query(uri)
    require(parameters["type"]=="recovery") {"Use a password recovery link."}
    val token=parameters["token"] ?: parameters["token_hash"] ?: error("Invalid recovery link.")
    require(Regex("^[a-zA-Z0-9_-]{20,256}$").matches(token)) {"Invalid recovery link."}
    return token
}
