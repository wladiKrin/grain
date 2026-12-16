package io.github.wladikrin.grain.quicklog

import org.json.JSONArray
import org.json.JSONObject

/** The JSON shared with lib/quicklog (mirror version 1, queue lines, the widget override). */
object QuickLogJson {
    fun mirror(s: String): Mirror? = try {
        val o = JSONObject(s)
        if (o.getInt("v") != 1) {
            null
        } else {
            val lenses = steps(o.getJSONArray("lenses")) { l ->
                LensScale(
                    l.getString("id"), l.getString("make"), l.getString("name"), l.getDouble("focal"),
                    steps(l.getJSONArray("apertures")) { Step(it.getString("label"), it.getDouble("value")) },
                )
            }
            val r = o.optJSONObject("roll")
            val next = next(o.getJSONObject("next"))
            Mirror(
                roll = r?.let {
                    RollInfo(
                        it.getString("id"), it.getInt("number"), it.getString("film"), it.getString("camera"),
                        it.getInt("size"), it.getInt("nextNumber"), it.getInt("iso"), str(it, "lastFrameId"),
                        it.optInt("frameCount", 0),
                    )
                },
                apertures = o.optJSONArray("apertures")
                    ?.let { a -> steps(a) { Step(it.getString("label"), it.getDouble("value")) } }
                    ?: emptyList(),
                saveLocation = o.getBoolean("saveLocation"),
                shooting = o.getBoolean("shooting"),
                next = next.copy(apertureLabel = apertureLabel(next, lenses)),
                shutters = steps(o.getJSONArray("shutters")) { Step(it.getString("label"), it.getDouble("seconds")) },
                lenses = lenses,
            )
        }
    } catch (e: Exception) {
        null
    }

    fun op(line: String): Op? = try {
        val o = JSONObject(line)
        val id = o.getString("id")
        when (o.getString("op")) {
            "add" -> Add(
                id, o.getString("rollId"), o.getLong("takenAtMs"), o.getInt("utcOffsetMinutes"), o.getInt("iso"),
                next(o.getJSONObject("settings")).let { it.copy(apertureLabel = it.aperture?.let(::fLabel)) },
            )
            "fix" -> Fix(id, o.getDouble("lat"), o.getDouble("lon"), dbl(o, "accuracy")?.toFloat())
            "remove" -> Remove(id)
            else -> null
        }
    } catch (e: Exception) {
        null
    }

    fun line(op: Op): String = when (op) {
        is Add -> JSONObject()
            .put("op", "add").put("id", op.id).put("rollId", op.rollId).put("takenAtMs", op.takenAtMs)
            .put("utcOffsetMinutes", op.utcOffsetMinutes).put("iso", op.iso).put("settings", json(op.settings))
        is Fix -> JSONObject()
            .put("op", "fix").put("id", op.id).put("lat", op.lat).put("lon", op.lon)
            .apply { if (op.accuracy != null) put("accuracy", op.accuracy.toDouble()) }
        is Remove -> JSONObject().put("op", "remove").put("id", op.id)
    }.toString()

    fun override(s: String): Override? = try {
        val o = JSONObject(s)
        val n = next(o.getJSONObject("next"))
        Override(o.getString("rollId"), str(o, "afterFrameId"), n.copy(apertureLabel = str(o, "apertureLabel")))
    } catch (e: Exception) {
        null
    }

    fun override(o: Override): String = JSONObject()
        .put("rollId", o.rollId)
        .put("afterFrameId", o.afterFrameId ?: JSONObject.NULL)
        .put("apertureLabel", o.next.apertureLabel ?: JSONObject.NULL)
        .put("next", json(o.next))
        .toString()

    private fun next(o: JSONObject) = Next(
        aperture = dbl(o, "aperture"),
        apertureLabel = null,
        shutter = str(o, "shutter"),
        seconds = dbl(o, "exposureTime"),
        lensId = str(o, "lensId"),
        lensMake = str(o, "lensMake"),
        lensName = str(o, "lensName"),
        focal = dbl(o, "focal"),
    )

    private fun json(n: Next): JSONObject = JSONObject()
        .put("aperture", n.aperture ?: JSONObject.NULL)
        .put("shutter", n.shutter ?: JSONObject.NULL)
        .put("exposureTime", n.seconds ?: JSONObject.NULL)
        .put("lensId", n.lensId ?: JSONObject.NULL)
        .put("lensMake", n.lensMake ?: JSONObject.NULL)
        .put("lensName", n.lensName ?: JSONObject.NULL)
        .put("focal", n.focal ?: JSONObject.NULL)

    /** The label of the lens's step with this f-number, else `f/` and the number. */
    private fun apertureLabel(n: Next, lenses: List<LensScale>): String? {
        val a = n.aperture ?: return null
        return lenses.firstOrNull { it.id == n.lensId }?.apertures?.firstOrNull { it.value == a }?.label ?: fLabel(a)
    }

    private fun fLabel(a: Double): String =
        "f/" + if (a == Math.rint(a)) a.toLong().toString() else a.toString()

    private fun str(o: JSONObject, k: String): String? = if (o.isNull(k)) null else o.getString(k)

    private fun dbl(o: JSONObject, k: String): Double? = if (!o.has(k) || o.isNull(k)) null else o.getDouble(k)

    private fun <T> steps(a: JSONArray, f: (JSONObject) -> T): List<T> =
        (0 until a.length()).map { f(a.getJSONObject(it)) }
}
