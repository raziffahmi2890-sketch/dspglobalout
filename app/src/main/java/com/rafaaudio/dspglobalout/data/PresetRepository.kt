package com.rafaaudio.dspglobalout.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(name = "rafa_dsp_presets")

class PresetRepository(private val context: Context) {
    private val keyUserPresets = stringPreferencesKey("user_presets_json")
    private val keyActivePresetId = stringPreferencesKey("active_preset_id")

    val userPresetsFlow: Flow<List<DspPreset>> = context.dspDataStore.data.map { prefs ->
        val raw = prefs[keyUserPresets].orEmpty()
        if (raw.isBlank()) emptyList() else decodePresets(raw)
    }

    val activePresetIdFlow: Flow<String> = context.dspDataStore.data.map { prefs ->
        prefs[keyActivePresetId] ?: "factory_flat"
    }

    suspend fun saveUserPreset(preset: DspPreset, existingUserPresets: List<DspPreset>) {
        val updated = existingUserPresets.filterNot { it.id == preset.id } + preset.copy(isFactory = false)
        context.dspDataStore.edit { prefs ->
            prefs[keyUserPresets] = encodePresets(updated)
            prefs[keyActivePresetId] = preset.id
        }
    }

    suspend fun deleteUserPreset(presetId: String, existingUserPresets: List<DspPreset>) {
        val updated = existingUserPresets.filterNot { it.id == presetId }
        context.dspDataStore.edit { prefs ->
            prefs[keyUserPresets] = encodePresets(updated)
            if (prefs[keyActivePresetId] == presetId) {
                prefs[keyActivePresetId] = "factory_flat"
            }
        }
    }

    suspend fun setActivePresetId(id: String) {
        context.dspDataStore.edit { prefs ->
            prefs[keyActivePresetId] = id
        }
    }

    private fun encodePresets(list: List<DspPreset>): String {
        val arr = JSONArray()
        list.forEach { p ->
            val obj = JSONObject()
            obj.put("id", p.id)
            obj.put("name", p.name)
            obj.put("category", p.category)

            val eqArr = JSONArray()
            p.eqBands.forEach { b ->
                eqArr.put(JSONObject().apply {
                    put("index", b.index)
                    put("label", b.label)
                    put("enabled", b.enabled)
                    put("freqHz", b.freqHz.toDouble())
                    put("gainDb", b.gainDb.toDouble())
                    put("q", b.q.toDouble())
                    put("type", b.type.name)
                })
            }
            obj.put("eqBands", eqArr)

            obj.put("cutFilters", JSONObject().apply {
                put("hpfEnabled", p.cutFilters.hpfEnabled)
                put("hpfFreqHz", p.cutFilters.hpfFreqHz.toDouble())
                put("hpfSlope", p.cutFilters.hpfSlope.name)
                put("lpfEnabled", p.cutFilters.lpfEnabled)
                put("lpfFreqHz", p.cutFilters.lpfFreqHz.toDouble())
                put("lpfSlope", p.cutFilters.lpfSlope.name)
            })

            val compArr = JSONArray()
            p.compBands.forEach { c ->
                compArr.put(JSONObject().apply {
                    put("index", c.index)
                    put("name", c.name)
                    put("rangeLabel", c.rangeLabel)
                    put("enabled", c.enabled)
                    put("thresholdDb", c.thresholdDb.toDouble())
                    put("ratio", c.ratio.toDouble())
                    put("attackMs", c.attackMs.toDouble())
                    put("releaseMs", c.releaseMs.toDouble())
                    put("makeupDb", c.makeupDb.toDouble())
                    put("kneeDb", c.kneeDb.toDouble())
                })
            }
            obj.put("compBands", compArr)

            obj.put("tube", JSONObject().apply {
                put("enabled", p.tube.enabled)
                put("drive", p.tube.drive.toDouble())
                put("mix", p.tube.mix.toDouble())
                put("warmth", p.tube.warmth.toDouble())
            })
            obj.put("imager", JSONObject().apply {
                put("enabled", p.imager.enabled)
                put("width", p.imager.width.toDouble())
                put("monoBassHz", p.imager.monoBassHz.toDouble())
            })
            obj.put("limiter", JSONObject().apply {
                put("enabled", p.limiter.enabled)
                put("ceilingDb", p.limiter.ceilingDb.toDouble())
                put("releaseMs", p.limiter.releaseMs.toDouble())
                put("softClip", p.limiter.softClip)
            })

            val orderArr = JSONArray()
            p.moduleOrder.forEach { orderArr.put(it.name) }
            obj.put("moduleOrder", orderArr)

            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodePresets(raw: String): List<DspPreset> = runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            val eqArr = obj.optJSONArray("eqBands")
            val eqBands = if (eqArr != null && eqArr.length() == 5) {
                List(5) { idx ->
                    val b = eqArr.getJSONObject(idx)
                    EqBand(
                        index = b.optInt("index", idx),
                        label = b.optString("label", "B${idx + 1}"),
                        enabled = b.optBoolean("enabled", true),
                        freqHz = b.optDouble("freqHz", 1000.0).toFloat(),
                        gainDb = b.optDouble("gainDb", 0.0).toFloat(),
                        q = b.optDouble("q", 1.0).toFloat(),
                        type = runCatching { EqFilterType.valueOf(b.optString("type")) }
                            .getOrDefault(EqFilterType.PEAKING)
                    )
                }
            } else defaultEqBands()

            val cf = obj.optJSONObject("cutFilters")
            val cutFilters = if (cf != null) CutFilterConfig(
                hpfEnabled = cf.optBoolean("hpfEnabled", false),
                hpfFreqHz = cf.optDouble("hpfFreqHz", 60.0).toFloat(),
                hpfSlope = runCatching { FilterSlope.valueOf(cf.optString("hpfSlope")) }.getOrDefault(FilterSlope.SLOPE_12),
                lpfEnabled = cf.optBoolean("lpfEnabled", false),
                lpfFreqHz = cf.optDouble("lpfFreqHz", 18000.0).toFloat(),
                lpfSlope = runCatching { FilterSlope.valueOf(cf.optString("lpfSlope")) }.getOrDefault(FilterSlope.SLOPE_12)
            ) else CutFilterConfig()

            val cArr = obj.optJSONArray("compBands")
            val compBands = if (cArr != null && cArr.length() == 4) {
                List(4) { idx ->
                    val c = cArr.getJSONObject(idx)
                    CompressorBand(
                        index = c.optInt("index", idx),
                        name = c.optString("name", "B$idx"),
                        rangeLabel = c.optString("rangeLabel", ""),
                        enabled = c.optBoolean("enabled", true),
                        thresholdDb = c.optDouble("thresholdDb", -18.0).toFloat(),
                        ratio = c.optDouble("ratio", 3.0).toFloat(),
                        attackMs = c.optDouble("attackMs", 12.0).toFloat(),
                        releaseMs = c.optDouble("releaseMs", 120.0).toFloat(),
                        makeupDb = c.optDouble("makeupDb", 0.0).toFloat(),
                        kneeDb = c.optDouble("kneeDb", 4.0).toFloat()
                    )
                }
            } else defaultCompBands()

            val tb = obj.optJSONObject("tube")
            val tube = if (tb != null) TubeConfig(
                enabled = tb.optBoolean("enabled", true),
                drive = tb.optDouble("drive", 0.25).toFloat(),
                mix = tb.optDouble("mix", 0.35).toFloat(),
                warmth = tb.optDouble("warmth", 0.4).toFloat()
            ) else TubeConfig()

            val im = obj.optJSONObject("imager")
            val imager = if (im != null) ImagerConfig(
                enabled = im.optBoolean("enabled", true),
                width = im.optDouble("width", 1.15).toFloat(),
                monoBassHz = im.optDouble("monoBassHz", 120.0).toFloat()
            ) else ImagerConfig()

            val lm = obj.optJSONObject("limiter")
            val limiter = if (lm != null) LimiterConfig(
                enabled = lm.optBoolean("enabled", true),
                ceilingDb = lm.optDouble("ceilingDb", -0.5).toFloat(),
                releaseMs = lm.optDouble("releaseMs", 80.0).toFloat(),
                softClip = lm.optBoolean("softClip", true)
            ) else LimiterConfig()

            val ordArr = obj.optJSONArray("moduleOrder")
            val order = if (ordArr != null && ordArr.length() == DspModuleId.entries.size) {
                List(ordArr.length()) { k ->
                    runCatching { DspModuleId.valueOf(ordArr.getString(k)) }
                        .getOrDefault(DspModuleId.entries[k])
                }.distinct().let { if (it.size == 5) it else DspModuleId.entries.toList() }
            } else DspModuleId.entries.toList()

            DspPreset(
                id = obj.getString("id"),
                name = obj.getString("name"),
                category = obj.optString("category", "Custom"),
                isFactory = false,
                eqBands = eqBands,
                cutFilters = cutFilters,
                compBands = compBands,
                tube = tube,
                imager = imager,
                limiter = limiter,
                moduleOrder = order
            )
        }
    }.getOrDefault(emptyList())
}
