package q2;

import q1.QueryById;
import q1.QueryByScore;
import q1.Student;


import java.io.Serializable;

// 查询请求类，封装客户端发送的查询请求
class QueryRequest implements Serializable {
    private String type; // 请求类型: "BY_ID" 或 "BY_SCORE_RANGE"
    private String param1; // 参数1: 学号或最小成绩
    private String param2; // 参数2: 最大成绩

    public QueryRequest(String type, String param1, String param2) {
        this.type = type;
        this.param1 = param1;
        this.param2 = param2;
    }

    public String getType() { return type; }
    public String getParam1() { return param1; }
    public String getParam2() { return param2; }
}

// 查询响应类，用于封装服务器返回的查询结果
class QueryResponse implements Serializable {
    private boolean success;
    private String message;
    private Student student; // 学生对象数据（学号查询）
    private int studentCount; // 学生数量（成绩区间）
    private double averageScore; // 平均成绩（成绩区间）

    public QueryResponse(boolean success, String message, Student student) {
        this.success = success;
        this.message = message;
        this.student = student;
    }

    public QueryResponse(boolean success, String message, int studentCount, double averageScore) {
        this.success = success;
        this.message = message;
        this.studentCount = studentCount;
        this.averageScore = averageScore;
    }

    @Override
    public String toString() {
        if (student != null) {
            return String.format("成功: %s, 消息: %s\n学生成绩: %s", success, message, student.grade());
        } else {
            return String.format("成功: %s, 消息: %s\n学生数量: %d, 平均成绩: %.2f",
                    success, message, studentCount, averageScore);
        }
    }
}

// 查询处理器类
class QueryProcessor {
    // 处理查询请求
    public static QueryResponse processQuery(QueryRequest request) {
        try {
            // 根据请求类型进行不同的查询处理
            switch (request.getType()) {
                case "BY_ID":
                    // 按学号查询
                    int studentId = Integer.parseInt(request.getParam1()); // 字符串转整形
                    Student student = QueryById.queryStudentByIdOnSocket(studentId);
                    if (student != null) {
                        return new QueryResponse(true, "查询完成", student);
                    } else {
                        return new QueryResponse(false, "未找到学生", null);
                    }
                case "BY_SCORE_RANGE":
                    // 按成绩区间查询
                    double minScore = Double.parseDouble(request.getParam1());
                    double maxScore = Double.parseDouble(request.getParam2());
                    double[] result = QueryByScore.queryStudentsByScoreRangeOnSocket(minScore, maxScore);
                    if (result != null) {
                        int studentCount = (int) result[0];
                        double averageScore = result[1];
                        return new QueryResponse(true, "查询完成", studentCount, averageScore);
                    } else {
                        return new QueryResponse(false, "查询失败", 0, 0.0);
                    }
                default:
                    return new QueryResponse(false, "未知查询类型", null);
            }
        } catch (Exception e) {
            return new QueryResponse(false, "查询错误: " + e.getMessage(), null);
        }
    }
}
