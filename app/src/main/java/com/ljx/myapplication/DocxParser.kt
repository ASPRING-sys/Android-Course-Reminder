package com.ljx.myapplication

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.util.zip.ZipFile

object DocxParser {

    // 核心解析函数：传入 docx 文件的路径，返回课程列表 (std::vector<Course>)
    fun parseSchedule(docxFile: File): List<Course> {
        val courseList = mutableListOf<Course>()

        // .docx 本质是 zip，我们直接读取它内部的 word/document.xml
        val zipFile = ZipFile(docxFile)
        val documentEntry = zipFile.getEntry("word/document.xml") ?: return emptyList()

        val inputStream = zipFile.getInputStream(documentEntry)

        // 使用 Android 自带的高效 XML 解析器 (类似 C++ 的 SAX 解析)
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(inputStream, "UTF-8")

        var eventType = parser.eventType
        var currentText = StringBuilder()
        var isInTable = false
        var isInCell = false

        var rowIndex = 0
        var colIndex = 0

        // 遍历 XML 节点
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name

            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (tagName) {
                        "w:tbl" -> isInTable = true
                        "w:tr" -> {
                            colIndex = 0 // 新的一行，列指针清零
                        }
                        "w:tc" -> {
                            isInCell = true
                            currentText.clear() // 清空 StringBuilder 准备接收新单元格内容
                        }
                        "w:p" -> {
                            // 遇到新的段落，加上换行符，方便后续按行分割
                            if (currentText.isNotEmpty()) {
                                currentText.append("\n")
                            }
                        }
                        "w:t" -> {
                            // 读取文本节点的内容
                            if (isInCell) {
                                currentText.append(parser.nextText())
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tagName) {
                        "w:tc" -> {
                            isInCell = false
                            // 只有在数据区（跳过表头行和左侧的时间列）才进行解析
                            if (rowIndex > 0 && colIndex > 1) {
                                val dayOfWeek = colIndex - 1 // 列坐标 2 对应星期一 (1)
                                val cellContent = currentText.toString().trim()

                                if (cellContent.isNotBlank() && cellContent.length > 5) {
                                    val parsedCourse = extractCourseData(cellContent, dayOfWeek)
                                    if (parsedCourse != null) {
                                        courseList.add(parsedCourse)
                                    }
                                }
                            }
                            colIndex++
                        }
                        "w:tr" -> rowIndex++
                        "w:tbl" -> isInTable = false
                    }
                }
            }
            eventType = parser.next()
        }

        zipFile.close()
        return courseList
    }

    // 正则表达式提取业务逻辑
    // 1. 正则表达式提取业务逻辑
    private fun extractCourseData(text: String, dayOfWeek: Int): Course? {
        val lines = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 3) return null

        val name = lines[0] // 第一行：课程名称
        val code = lines[1] // 第二行：课程代码
        val details = lines.drop(2).joinToString(" ") // 其余行合并

        // --- 核心修改：解析周次 (支持 1~12, 12, 1,3,5,7 格式) ---
        val weeks = mutableListOf<Int>()
        // 第一步：先抓取括号内“周”前面的所有内容，例如 (1~12周) 抓出 "1~12"
        val weekContentRegex = Regex("""\(([^()]+)周\)""")
        val weekMatch = weekContentRegex.find(details)

        if (weekMatch != null) {
            val rawWeekStr = weekMatch.groupValues[1] // 拿到 "1~12" 或 "1,3,5,7"
            weeks.addAll(parseWeeks(rawWeekStr))
        }

        // --- 解析节次 (保持不变) ---
        var startNode = 0
        var endNode = 0
        val nodeRegex = Regex("""\((\d+)-(\d+)节\)""")
        val nodeMatch = nodeRegex.find(details)
        if (nodeMatch != null) {
            startNode = nodeMatch.groupValues[1].toInt()
            endNode = nodeMatch.groupValues[2].toInt()
        }

        val locationAndTeacher = if (nodeMatch != null) {
            details.substring(nodeMatch.range.last + 1).trim()
        } else {
            details
        }

        return Course(0, name, code, weeks, startNode, endNode, locationAndTeacher, dayOfWeek)
    }

    // 2. 新增：万能周次解析器 (私有函数)
    private fun parseWeeks(weekStr: String): List<Int> {
        val result = mutableListOf<Int>()
        try {
            // 先处理逗号，比如 "1,3,5,7" 或 "1~5,7,9~12"
            val parts = weekStr.split(",")
            for (part in parts) {
                val trimmed = part.trim()
                // 处理范围格式：1~12 或 1-12
                if (trimmed.contains("~") || trimmed.contains("-")) {
                    val rangeParts = trimmed.split("~", "-")
                    if (rangeParts.size == 2) {
                        val start = rangeParts[0].toIntOrNull() ?: continue
                        val end = rangeParts[1].toIntOrNull() ?: continue
                        for (i in start..end) result.add(i)
                    }
                }
                // 处理单一周次：12
                else {
                    val num = trimmed.toIntOrNull()
                    if (num != null) result.add(num)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result.distinct().sorted() // 去重并排序，保证逻辑健壮
    }
} // DocxParser 结束