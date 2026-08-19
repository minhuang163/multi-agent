package com.huangmin.agentscope.tool;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.agentscope.core.tool.Tool;
import io.agentscope.core.tool.ToolParam;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class WeatherTool {

    private static final Logger log = LoggerFactory.getLogger(WeatherTool.class);
    private static final String GEOCODE_URL = "https://geocoding-api.open-meteo.com/v1/search";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast";

    private static final java.util.Map<String, String> CHINESE_TO_ENGLISH =
            new java.util.HashMap<>();

    static {
        CHINESE_TO_ENGLISH.put("北京", "Beijing");
        CHINESE_TO_ENGLISH.put("上海", "Shanghai");
        CHINESE_TO_ENGLISH.put("广州", "Guangzhou");
        CHINESE_TO_ENGLISH.put("深圳", "Shenzhen");
        CHINESE_TO_ENGLISH.put("杭州", "Hangzhou");
        CHINESE_TO_ENGLISH.put("成都", "Chengdu");
        CHINESE_TO_ENGLISH.put("武汉", "Wuhan");
        CHINESE_TO_ENGLISH.put("南京", "Nanjing");
        CHINESE_TO_ENGLISH.put("西安", "Xi'an");
        CHINESE_TO_ENGLISH.put("重庆", "Chongqing");
        CHINESE_TO_ENGLISH.put("天津", "Tianjin");
        CHINESE_TO_ENGLISH.put("苏州", "Suzhou");
        CHINESE_TO_ENGLISH.put("郑州", "Zhengzhou");
        CHINESE_TO_ENGLISH.put("长沙", "Changsha");
        CHINESE_TO_ENGLISH.put("青岛", "Qingdao");
        CHINESE_TO_ENGLISH.put("沈阳", "Shenyang");
        CHINESE_TO_ENGLISH.put("济南", "Jinan");
        CHINESE_TO_ENGLISH.put("合肥", "Hefei");
        CHINESE_TO_ENGLISH.put("福州", "Fuzhou");
        CHINESE_TO_ENGLISH.put("厦门", "Xiamen");
        CHINESE_TO_ENGLISH.put("昆明", "Kunming");
        CHINESE_TO_ENGLISH.put("南宁", "Nanning");
        CHINESE_TO_ENGLISH.put("贵阳", "Guiyang");
        CHINESE_TO_ENGLISH.put("哈尔滨", "Harbin");
        CHINESE_TO_ENGLISH.put("长春", "Changchun");
        CHINESE_TO_ENGLISH.put("大连", "Dalian");
        CHINESE_TO_ENGLISH.put("无锡", "Wuxi");
        CHINESE_TO_ENGLISH.put("宁波", "Ningbo");
        CHINESE_TO_ENGLISH.put("温州", "Wenzhou");
        CHINESE_TO_ENGLISH.put("佛山", "Foshan");
        CHINESE_TO_ENGLISH.put("东莞", "Dongguan");
        CHINESE_TO_ENGLISH.put("珠海", "Zhuhai");
        CHINESE_TO_ENGLISH.put("中山", "Zhongshan");
        CHINESE_TO_ENGLISH.put("惠州", "Huizhou");
        CHINESE_TO_ENGLISH.put("汕头", "Shantou");
        CHINESE_TO_ENGLISH.put("海口", "Haikou");
        CHINESE_TO_ENGLISH.put("三亚", "Sanya");
        CHINESE_TO_ENGLISH.put("兰州", "Lanzhou");
        CHINESE_TO_ENGLISH.put("太原", "Taiyuan");
        CHINESE_TO_ENGLISH.put("石家庄", "Shijiazhuang");
        CHINESE_TO_ENGLISH.put("呼和浩特", "Hohhot");
        CHINESE_TO_ENGLISH.put("乌鲁木齐", "Urumqi");
        CHINESE_TO_ENGLISH.put("西宁", "Xining");
        CHINESE_TO_ENGLISH.put("银川", "Yinchuan");
        CHINESE_TO_ENGLISH.put("拉萨", "Lhasa");
        CHINESE_TO_ENGLISH.put("香港", "Hong Kong");
        CHINESE_TO_ENGLISH.put("澳门", "Macau");
        CHINESE_TO_ENGLISH.put("台北", "Taipei");
    }

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Tool(name = "get_weather", description = "获取指定城市的天气预报，包括温度、天气状况、湿度、风速等信息")
    public String getWeather(@ToolParam(name = "city", description = "城市名称") String city) {
        try {
            log.info("获取天气: city={}", city);
            String coordinates = geocode(city);
            if (coordinates == null) {
                log.warn("无法找到城市 '{}' 的位置信息", city);
                return "无法找到城市 '" + city + "' 的位置信息";
            }

            String[] latLon = coordinates.split(",");
            log.info("获取天气预报: lat={}, lon={}", latLon[0], latLon[1]);
            String forecast = getForecast(latLon[0], latLon[1]);
            log.info("天气预报结果: {}", forecast);
            return forecast;
        } catch (Exception e) {
            log.error("获取天气失败", e);
            return "获取天气失败: " + e.getMessage();
        }
    }

    private String geocode(String city) throws Exception {
        String englishCity = CHINESE_TO_ENGLISH.getOrDefault(city, city);
        log.info("城市名转换: {} -> {}", city, englishCity);

        String url =
                GEOCODE_URL
                        + "?name="
                        + java.net.URLEncoder.encode(englishCity, "UTF-8")
                        + "&count=1";
        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        log.info("地理编码响应: status={}, body={}", response.statusCode(), response.body());

        JsonNode root = objectMapper.readTree(response.body());

        if (root.has("results")
                && root.get("results").isArray()
                && root.get("results").size() > 0) {
            JsonNode result = root.get("results").get(0);
            double lat = result.get("latitude").asDouble();
            double lon = result.get("longitude").asDouble();
            log.info("地理编码成功: {} -> ({}, {})", city, lat, lon);
            return lat + "," + lon;
        }

        log.warn("地理编码失败: 未找到城市 '{}' 的位置信息", city);
        return null;
    }

    private String getForecast(String lat, String lon) throws Exception {
        String url =
                FORECAST_URL
                        + "?latitude="
                        + lat
                        + "&longitude="
                        + lon
                        + "&current=temperature_2m,weather_code,relative_humidity_2m,wind_speed_10m"
                        + "&daily=temperature_2m_max,temperature_2m_min,weather_code"
                        + "&timezone=Asia/Shanghai";

        log.info("请求天气预报: {}", url);

        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();

        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        log.info("天气预报响应状态: {}, 响应体: {}", response.statusCode(), response.body());

        JsonNode root = objectMapper.readTree(response.body());
        log.info("JSON解析结果: has current={}, has daily={}", root.has("current"), root.has("daily"));

        StringBuilder result = new StringBuilder();

        if (root.has("current")) {
            JsonNode current = root.get("current");
            log.info("current字段内容: {}", current);
            double temp =
                    current.has("temperature_2m") ? current.get("temperature_2m").asDouble() : 0;
            int weatherCode = current.has("weather_code") ? current.get("weather_code").asInt() : 0;
            int humidity =
                    current.has("relative_humidity_2m")
                            ? current.get("relative_humidity_2m").asInt()
                            : 0;
            double windSpeed =
                    current.has("wind_speed_10m") ? current.get("wind_speed_10m").asDouble() : 0;

            result.append("【当前天气】\n");
            result.append("温度: ").append(temp).append("°C\n");
            result.append("天气: ").append(getWeatherDescription(weatherCode)).append("\n");
            result.append("湿度: ").append(humidity).append("%\n");
            result.append("风速: ").append(windSpeed).append(" km/h\n");
        }

        if (root.has("daily")) {
            JsonNode daily = root.get("daily");
            JsonNode dates = daily.get("time");
            JsonNode maxTemp = daily.get("temperature_2m_max");
            JsonNode minTemp = daily.get("temperature_2m_min");
            JsonNode weatherCodes = daily.get("weather_code");

            result.append("\n【未来几天预报】\n");
            for (int i = 0; i < Math.min(3, dates.size()); i++) {
                result.append(dates.get(i).asText()).append(": ");
                result.append(getWeatherDescription(weatherCodes.get(i).asInt())).append(", ");
                result.append(minTemp.get(i).asDouble())
                        .append("°C ~ ")
                        .append(maxTemp.get(i).asDouble())
                        .append("°C\n");
            }
        }

        return result.toString();
    }

    private String getWeatherDescription(int code) {
        if (code >= 0 && code <= 3) return "晴";
        if (code >= 45 && code <= 48) return "雾";
        if (code >= 51 && code <= 67) return "雨";
        if (code >= 71 && code <= 86) return "雪";
        if (code >= 95 && code <= 99) return "雷暴";
        return "多云";
    }
}
