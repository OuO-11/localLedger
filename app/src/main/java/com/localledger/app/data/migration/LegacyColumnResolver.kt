package com.localledger.app.data.migration

import java.util.Locale

object LegacyColumnResolver {

    fun resolve(available: Collection<String>, candidates: List<String>): String? {
        val lowerToActual = LinkedHashMap<String, String>(available.size)
        for (col in available) {
            val key = col.lowercase(Locale.ROOT)
            if (!lowerToActual.containsKey(key)) {
                lowerToActual[key] = col
            }
        }
        for (candidate in candidates) {
            val match = lowerToActual[candidate.lowercase(Locale.ROOT)]
            if (match != null) return match
        }
        return null
    }

    object Asset {
        val ID = listOf("_id", "id")
        val NAME = listOf("name", "title")
        val TYPE = listOf("type", "kind")
        val MONEY = listOf("money", "amount", "balance", "price")
        val LINK = listOf("linkid", "link_id", "link")
        val DAY = listOf("day", "payday", "pay_day")
        val SORT = listOf("sort", "orders", "order_no", "seq", "position")
    }

    object Category {
        val ID = listOf("_id", "id")
        val TYPE = listOf("type", "kind")
        val NAME = listOf("name", "title", "category")
        val SORT = listOf("sort", "orders", "order_no", "seq", "position")
    }

    object Cashbook {
        val ID = listOf("_id", "id")
        val YEAR = listOf("year")
        val MONTH = listOf("month")
        val DAY = listOf("day", "date")
        val TIME = listOf("time")
        val HOUR = listOf("hour")
        val MINUTE = listOf("minute", "min")
        val TYPE = listOf("type")
        val ASSET = listOf("asset")
        val NAME = listOf("name", "asset_name")
        val NAME2 = listOf("name2", "asset_name2")
        val MONEY = listOf("money", "amount", "price", "cost")
        val CATEGORY = listOf("category", "categoryid", "category_id", "cate", "bigcategory")
        val CONTENT = listOf("content", "contents", "title", "item", "detail", "subject")
        val MEMO = listOf("memo", "note")
        val LOWCATEGORY = listOf("lowcategory", "low_category", "subcategory")
        val FANID = listOf("fanid", "fan_id", "fan")
    }

    object Budget {
        val YEAR = listOf("year")
        val MONTH = listOf("month")
        val CATEGORY = Cashbook.CATEGORY
        val MONEY = listOf("money", "amount", "price", "budget")
    }

    object Fan {
        val ID = listOf("_id", "id", "fanid")
        val NAME = listOf("name", "title", "content")
    }
}
