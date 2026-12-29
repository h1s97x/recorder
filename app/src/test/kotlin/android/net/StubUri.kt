package android.net

import android.os.Parcel

/**
 * Minimal [Uri] for JVM unit tests. The framework stub's constructor is package-private, so this
 * implementation lives in package `android.net`; production collaborators under test only pass it through.
 */
internal class StubUri : Uri() {
    override fun buildUpon(): Uri.Builder = error("not used")
    override fun getAuthority(): String? = null
    override fun getEncodedAuthority(): String? = null
    override fun getEncodedFragment(): String? = null
    override fun getEncodedPath(): String? = null
    override fun getEncodedQuery(): String? = null
    override fun getEncodedSchemeSpecificPart(): String? = null
    override fun getEncodedUserInfo(): String? = null
    override fun getFragment(): String? = null
    override fun getHost(): String? = null
    override fun getLastPathSegment(): String? = null
    override fun getPath(): String? = null
    override fun getPathSegments(): List<String> = emptyList()
    override fun getPort(): Int = -1
    override fun getQuery(): String? = null
    override fun getScheme(): String = "stub"
    override fun getSchemeSpecificPart(): String = ""
    override fun getUserInfo(): String? = null
    override fun isHierarchical(): Boolean = false
    override fun isRelative(): Boolean = false
    override fun describeContents(): Int = 0
    override fun writeToParcel(dest: Parcel, flags: Int) {
        error("not used")
    }
    override fun toString(): String = "stub://document"
}
