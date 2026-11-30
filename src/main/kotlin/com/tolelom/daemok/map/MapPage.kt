package com.tolelom.daemok.map

object MapPage {
    fun html(): String =
        resource("/web/index.html")
            .replace("<!--DAGRE-->", script(resource("/web/dagre.min.js")))
            .replace("<!--VIEW-->", script(resource("/web/view.js")))
            .replace("<!--APP-->", script(resource("/web/app.js")))

    private fun script(source: String): String = "<script>\n$source\n</script>"

    private fun resource(path: String): String = MapPage::class.java.getResource(path)!!.readText()
}
