package com.ljx.myapplication // 替换为你的真实包名
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView


// Adapter 相当于一个工厂，负责把内存里的 Course 对象，塞进 item_course.xml 画布里
class CourseAdapter(private val courseList: List<Course>) : RecyclerView.Adapter<CourseAdapter.CourseViewHolder>() {

    // ViewHolder 相当于 C++ 中保存界面控件指针的结构体，避免每次渲染都去 findViewById 浪费性能
    class CourseViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvCourseName: TextView = itemView.findViewById(R.id.tvCourseName)
        val tvTime: TextView = itemView.findViewById(R.id.tvTime)
        val tvLocation: TextView = itemView.findViewById(R.id.tvLocation)
    }

    // 1. 创建新的卡片画面
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CourseViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_course, parent, false)
        return CourseViewHolder(view)
    }

    // 2. 把数据绑定到卡片上
    // --- 修改 CourseAdapter 的显示逻辑 ---

    override fun onBindViewHolder(holder: CourseViewHolder, position: Int) {
        val course = courseList[position]

        val realTime = TimeUtils.getTimeRange(course.startNode).first

        // 1. 基础信息赋值（灵魂所在，不能丢）
        holder.tvCourseName.text = course.name
        holder.tvLocation.text = course.locationAndTeacher

        // 2. 获取关键时间节点
        val minutesUntilStart = TimeUtils.getMinutesUntil(course.startNode)
        val timeStart = TimeUtils.getTimeRange(course.startNode).first
        // 3. 核心状态判定逻辑
        when {
            // 场景 A：还没上课（倒计时阶段）
            minutesUntilStart > 0 -> {
                if (minutesUntilStart <= 60) {
                    holder.tvTime.text = "${minutesUntilStart}分钟后上课 [$timeStart]"
                    holder.tvTime.setTextColor(android.graphics.Color.parseColor("#FF0000")) // 鲜红
                    holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#FFEBEE"))
                } else {
                    holder.tvTime.text = "${TimeUtils.getCountdownText(course.startNode)} [$timeStart]"
                    holder.tvTime.setTextColor(android.graphics.Color.parseColor("#33691E")) // 深绿
                    holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#FFFFFF"))
                }
            }

            // 场景 B：正在上课（重点：这里利用了 startNode 和 endNode，完美覆盖课间 5 分钟）
            TimeUtils.isCurrentlyInClass(course.startNode, course.endNode) -> {
                holder.tvTime.text = "正在上课中 ($timeStart 开始)"
                holder.tvTime.setTextColor(android.graphics.Color.parseColor("#FF9800")) // 橙色
                holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#FFF3E0"))
            }

            // 场景 C：已经彻底下课
            else -> {
                holder.tvTime.text = "已结束"
                holder.tvTime.setTextColor(android.graphics.Color.GRAY) // 灰色
                holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#F5F5F5"))
            }
        }
    }

    // 3. 告诉列表总共有多少条数据
    override fun getItemCount(): Int {
        return courseList.size
    }
}