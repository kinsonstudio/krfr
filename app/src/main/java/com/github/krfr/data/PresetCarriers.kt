package com.github.krfr.data

object PresetCarriers {
    data class CarrierPreset(
        /** 简体中文显示名（数据默认） */
        val name: String,
        /** 英文显示名 */
        val enName: String,
        /** 繁体中文显示名 */
        val twName: String,
        /** 保存到配置里的运营商名称（英文品牌名，稳定存储） */
        val displayName: String,
        val region: String,
        // One representative PLMN per brand, checked against AOSP carrier_list.textpb
        // (TelephonyProvider, version 134217771). Preserve leading zeroes in the MNC.
        val numeric: String?
    )

    val presets = listOf(
        // 中国大陆运营商
        CarrierPreset("中国移动", "China Mobile", "中國移動", "China Mobile", "CN", "46000"),
        CarrierPreset("中国联通", "China Unicom", "中國聯通", "China Unicom", "CN", "46001"),
        CarrierPreset("中国电信", "China Telecom", "中國電信", "China Telecom", "CN", "46003"),

        // 中国香港运营商
        CarrierPreset("中国移动香港", "CMHK", "中國移動香港", "CMHK", "HK", "45412"),
        CarrierPreset("香港电讯", "HKT", "香港電訊", "HKT", "HK", "45416"),
        CarrierPreset("3香港", "3HK", "3 香港", "3HK", "HK", "45403"),
        CarrierPreset("SmarTone", "SmarTone", "SmarTone", "SmarTone", "HK", "45406"),

        // 中国澳门运营商
        CarrierPreset("澳门电讯", "CTM", "澳門電訊", "CTM", "MO", "45501"),
        CarrierPreset("3澳门", "3 Macau", "3 澳門", "3 Macau", "MO", "45503"),

        // 中国台湾运营商
        CarrierPreset("中华电信", "Chunghwa Telecom", "中華電信", "Chunghwa Telecom", "TW", "46692"),
        CarrierPreset("台湾大哥大", "Taiwan Mobile", "台灣大哥大", "Taiwan Mobile", "TW", "46697"),
        CarrierPreset("远传电信", "FarEasTone", "遠傳電信", "FarEasTone", "TW", "46601"),

        // 日本运营商
        CarrierPreset("NTT docomo", "NTT docomo", "NTT docomo", "NTT docomo", "JP", "44010"),
        CarrierPreset("au", "au by KDDI", "au by KDDI", "au by KDDI", "JP", "44050"),
        CarrierPreset("Softbank", "Softbank", "Softbank", "Softbank", "JP", "44020"),
        CarrierPreset("Rakuten", "Rakuten Mobile", "Rakuten Mobile", "Rakuten Mobile", "JP", "44011"),

        // 韩国运营商
        CarrierPreset("SK Telecom", "SK Telecom", "SK Telecom", "SK Telecom", "KR", "45005"),
        CarrierPreset("KT", "KT Corporation", "KT Corporation", "KT Corporation", "KR", "45008"),
        CarrierPreset("LG U+", "LG U+", "LG U+", "LG U+", "KR", "45006"),

        // 美国运营商
        CarrierPreset("AT&T", "AT&T", "AT&T", "AT&T", "US", "310410"),
        CarrierPreset("T-Mobile", "T-Mobile USA", "T-Mobile USA", "T-Mobile USA", "US", "310260"),
        CarrierPreset("Verizon", "Verizon", "Verizon", "Verizon", "US", "311480"),
        CarrierPreset("Sprint", "Sprint", "Sprint", "Sprint", "US", "310120"),

        // 英国运营商
        CarrierPreset("EE", "EE", "EE", "EE", "GB", "23430"),
        CarrierPreset("O2", "O2 UK", "O2 UK", "O2 UK", "GB", "23410"),
        CarrierPreset("Three", "Three UK", "Three UK", "Three UK", "GB", "23420"),
        CarrierPreset("Vodafone", "Vodafone UK", "Vodafone UK", "Vodafone UK", "GB", "23415"),

        // 新加坡运营商
        CarrierPreset("Singtel", "Singtel", "Singtel", "Singtel", "SG", "52501"),
        CarrierPreset("StarHub", "StarHub", "StarHub", "StarHub", "SG", "52505"),
        CarrierPreset("M1", "M1", "M1", "M1", "SG", "52503"),

        // 马来西亚运营商
        CarrierPreset("Maxis", "Maxis", "Maxis", "Maxis", "MY", "50212"),
        CarrierPreset("Celcom", "Celcom", "Celcom", "Celcom", "MY", "50219"),
        CarrierPreset("Digi", "Digi", "Digi", "Digi", "MY", "50216"),
        CarrierPreset("U Mobile", "U Mobile", "U Mobile", "U Mobile", "MY", "50218"),

        // 泰国运营商
        CarrierPreset("AIS", "AIS", "AIS", "AIS", "TH", "52001"),
        CarrierPreset("DTAC", "DTAC", "DTAC", "DTAC", "TH", "52005"),
        CarrierPreset("True Move H", "True Move H", "True Move H", "True Move H", "TH", "52004"),

        // 越南运营商
        CarrierPreset("Viettel", "Viettel Mobile", "Viettel Mobile", "Viettel Mobile", "VN", "45204"),
        CarrierPreset("Vinaphone", "Vinaphone", "Vinaphone", "Vinaphone", "VN", "45202"),
        CarrierPreset("Mobifone", "Mobifone", "Mobifone", "Mobifone", "VN", "45201"),

        // 印度尼西亚运营商
        CarrierPreset("Telkomsel", "Telkomsel", "Telkomsel", "Telkomsel", "ID", "51010"),
        CarrierPreset("Indosat", "Indosat Ooredoo", "Indosat Ooredoo", "Indosat Ooredoo", "ID", "51001"),
        CarrierPreset("XL Axiata", "XL Axiata", "XL Axiata", "XL Axiata", "ID", "51011"),

        // 菲律宾运营商
        CarrierPreset("Globe", "Globe Telecom", "Globe Telecom", "Globe Telecom", "PH", "51502"),
        CarrierPreset("Smart", "Smart Communications", "Smart Communications", "Smart Communications", "PH", "51503"),
        CarrierPreset("DITO", "DITO Telecommunity", "DITO Telecommunity", "DITO Telecommunity", "PH", "51566"),

        // 印度运营商
        CarrierPreset("Jio", "Reliance Jio", "Reliance Jio", "Reliance Jio", "IN", "405854"),
        CarrierPreset("Airtel", "Bharti Airtel", "Bharti Airtel", "Bharti Airtel", "IN", "40410"),
        CarrierPreset("Vi", "Vodafone Idea", "Vodafone Idea", "Vodafone Idea", "IN", "40420"),

        // 澳大利亚运营商
        CarrierPreset("Telstra", "Telstra", "Telstra", "Telstra", "AU", "50501"),
        CarrierPreset("Optus", "Optus", "Optus", "Optus", "AU", "50502"),
        CarrierPreset("Vodafone", "Vodafone AU", "Vodafone AU", "Vodafone AU", "AU", "50503"),

        // 加拿大运营商
        CarrierPreset("Bell", "Bell Mobility", "Bell Mobility", "Bell Mobility", "CA", "302610"),
        CarrierPreset("Rogers", "Rogers Wireless", "Rogers Wireless", "Rogers Wireless", "CA", "302720"),
        CarrierPreset("Telus", "Telus Mobility", "Telus Mobility", "Telus Mobility", "CA", "302220"),

        // 德国运营商
        CarrierPreset("Telekom", "T-Mobile DE", "T-Mobile DE", "T-Mobile DE", "DE", "26201"),
        CarrierPreset("Vodafone", "Vodafone DE", "Vodafone DE", "Vodafone DE", "DE", "26202"),
        CarrierPreset("O2", "O2 DE", "O2 DE", "O2 DE", "DE", "26207"),

        // 法国运营商
        CarrierPreset("Orange", "Orange FR", "Orange FR", "Orange FR", "FR", "20801"),
        CarrierPreset("SFR", "SFR", "SFR", "SFR", "FR", "20810"),
        CarrierPreset("Free", "Free Mobile", "Free Mobile", "Free Mobile", "FR", "20815"),
        CarrierPreset("Bouygues", "Bouygues Telecom", "Bouygues Telecom", "Bouygues Telecom", "FR", "20820"),

        // 意大利运营商
        CarrierPreset("TIM", "Telecom Italia", "Telecom Italia", "Telecom Italia", "IT", "22201"),
        CarrierPreset("Vodafone", "Vodafone IT", "Vodafone IT", "Vodafone IT", "IT", "22210"),
        CarrierPreset("Wind Tre", "Wind Tre", "Wind Tre", "Wind Tre", "IT", "22288"),

        // 西班牙运营商
        CarrierPreset("Movistar", "Movistar", "Movistar", "Movistar", "ES", "21407"),
        CarrierPreset("Vodafone", "Vodafone ES", "Vodafone ES", "Vodafone ES", "ES", "21401"),
        CarrierPreset("Orange", "Orange ES", "Orange ES", "Orange ES", "ES", "21403"),

        // 俄罗斯运营商
        CarrierPreset("MTS", "MTS", "MTS", "MTS", "RU", "25001"),
        CarrierPreset("MegaFon", "MegaFon", "MegaFon", "MegaFon", "RU", "25002"),
        CarrierPreset("Beeline", "Beeline", "Beeline", "Beeline", "RU", "25099"),

        // 巴西运营商
        CarrierPreset("Vivo", "Vivo", "Vivo", "Vivo", "BR", "72406"),
        CarrierPreset("Claro", "Claro", "Claro", "Claro", "BR", "72405"),
        CarrierPreset("TIM", "TIM Brasil", "TIM Brasil", "TIM Brasil", "BR", "72402"),

        // 自定义选项
        CarrierPreset("自定义", "Custom", "自訂", "", "", null),

        // Append new presets so restored drafts keep their original indices.
        CarrierPreset("MEO", "MEO", "MEO", "MEO", "PT", "26806"),
        CarrierPreset("Spark", "Spark", "Spark", "Spark", "NZ", "53005"),
        CarrierPreset("Telcel", "Telcel", "Telcel", "Telcel", "MX", "334020"),
        CarrierPreset("Claro", "Claro Argentina", "Claro", "Claro Argentina", "AR", "722310"),
        CarrierPreset("Vodacom", "Vodacom", "Vodacom", "Vodacom", "ZA", "65501")
    )

    fun defaultFor(region: String): CarrierPreset? = presets.firstOrNull {
        it.region == region && it.numeric != null && (region != "US" || it.displayName == "T-Mobile USA")
    }

    fun match(region: String, name: String): CarrierPreset? {
        val brand = name.trim()
        if (brand.isEmpty()) return null
        return presets.singleOrNull { preset ->
            preset.numeric != null && (region.isEmpty() || preset.region == region) &&
                (preset.displayName.equals(brand, true) || preset.name.equals(brand, true) ||
                    preset.twName.equals(brand, true) || preset.enName.equals(brand, true))
        }
    }
}

/** 按当前应用语言取运营商显示名：en / zh-CN / zh-TW */
fun PresetCarriers.CarrierPreset.nameFor(lang: String?): String = when (lang) {
    "zh-CN" -> name
    "zh-TW" -> twName
    else -> enName
}
