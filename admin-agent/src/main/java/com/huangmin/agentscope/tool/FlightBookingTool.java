package com.huangmin.agentscope.tool;

import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class FlightBookingTool {

    private static final Logger log = LoggerFactory.getLogger(FlightBookingTool.class);

    @Tool(name = "book_flight_agent", description = "搜索航班、预订机票、查询票价等出行服务")
    public String handleFlightRequest(
            @ToolParam(name = "message", description = "用户的航班查询或预订请求") String message) {
        log.info("处理航班请求: {}", message);

        if (message.contains("查询") || message.contains("查") || message.contains("搜索")) {
            return """
            【航班查询结果】
            🛫 北京 → 上海

            航班号 | 起飞时间 | 到达时间 | 价格
            --------|----------|----------|------
            CA1234 | 08:00    | 10:30    | ¥890
            MU5678 | 09:30    | 12:00    | ¥750
            HU9012 | 14:00    | 16:30    | ¥680

            请选择航班号进行预订。
            """;
        } else if (message.contains("预订") || message.contains("买") || message.contains("订")) {
            return """
            【机票预订成功】

            ✅ 预订信息：
            - 航班号：CA1234
            - 日期：2024-12-20
            - 起飞时间：08:00
            - 到达时间：10:30
            - 出发地：北京
            - 目的地：上海
            - 乘客：张三
            - 票价：¥890

            订单号：ORDER-20241220-CA1234-001

            请在2小时内完成支付。
            """;
        } else {
            return """
            【航班服务】
            我可以帮您：
            - 查询航班信息
            - 预订机票
            - 查询票价

            请告诉我您的需求，例如：
            "查询明天从北京到上海的航班"
            "预订CA1234航班"
            """;
        }
    }
}
