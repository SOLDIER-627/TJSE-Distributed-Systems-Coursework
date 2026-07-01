package q1;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class QueryByScore {
    // 索引节点类
    private static class IndexNode {
        int score; // 语文成绩整数值
        long filePosition; // 在dat2文件中的位置
        IndexNode left; // 左子树
        IndexNode right; // 右子树

        IndexNode(int score, long filePosition) {
            this.score = score;
            this.filePosition = filePosition;
        }
    }

    // 学生成绩区间结果类
    private static class ScoreRangeResult {
        List<Student> students = new ArrayList<>();
        double totalChinese = 0.0;
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.print("请输入第一个语文成绩：");
        double score1 = scanner.nextDouble();
        System.out.print("请输入第二个语文成绩：");
        double score2 = scanner.nextDouble();

        // 确定查询区间
        double minScore = Math.min(score1, score2);
        double maxScore = Math.max(score1, score2);

        queryStudentsByScoreRange(minScore, maxScore);
    }

    public static long queryStudentsByScoreRange(double minScore, double maxScore) {
        long startTime = System.currentTimeMillis();
        String indexFileName = "2354100-hw2.idx";
        String dataFileName = "2354100-hw2.dat2";
        try {
            // 读取索引文件，构建二叉平衡树
            IndexNode root = readIndexTree(indexFileName);
            // 查找最大小于等于minScore的整数（floor）
            int lowerBound = (int) Math.floor(minScore);
            // 查找最小大于等于maxScore的整数（ceil）
            int upperBound = (int) Math.ceil(maxScore);
            // 这里要注意，成绩是递减的，所以成绩高的在前面，也就是start应该从成绩高的开始
            // 查找lowerBound对应的文件位置
            Long startPosition = findCeilPosition(root, upperBound);
            //System.out.println("成绩上界：" + upperBound + " 起始位置: " + startPosition);
            // 查找upperBound对应的文件位置
            Long endPosition = findFloorPosition(root, lowerBound);
            //System.out.println("成绩下界：" + lowerBound + " 结束位置: " + endPosition);
            // 读取学生数据
            ScoreRangeResult result = new ScoreRangeResult();
            // 从startPosition开始读取，筛选在[minScore, maxScore]区间的学生
            if (startPosition != null) {
                readStudentsInRange(dataFileName, startPosition, endPosition, minScore, maxScore, result);
            }
            long endTime = System.currentTimeMillis();
            long timeCost = endTime - startTime;
            // 输出结果
            System.out.println("查询区间 [" + minScore + ", " + maxScore + "] 的学生信息：");
            System.out.println("学生数量：" + result.students.size());
            if (!result.students.isEmpty()) {
                double averageScore = result.totalChinese / result.students.size();
                System.out.printf("平均成绩：%.2f\n", averageScore);
            } else {
                System.out.println("平均成绩：0.00");
            }
            System.out.println("查询耗时：" + timeCost + "ms");
            return timeCost;
        } catch (IOException e) {
            System.err.println("查询错误：" + e.getMessage());
            return -1;
        }
    }

    public static double[] queryStudentsByScoreRangeOnSocket(double minScore, double maxScore) {
        String indexFileName = "2354100-hw2.idx";
        String dataFileName = "2354100-hw2.dat2";
        try {
            // 读取索引文件，构建二叉平衡树
            IndexNode root = readIndexTree(indexFileName);
            // 查找最大小于等于minScore的整数（floor）
            int lowerBound = (int) Math.floor(minScore);
            // 查找最小大于等于maxScore的整数（ceil）
            int upperBound = (int) Math.ceil(maxScore);
            // 这里要注意，成绩是递减的，所以成绩高的在前面，也就是start应该从成绩高的开始
            // 查找lowerBound对应的文件位置
            Long startPosition = findCeilPosition(root, upperBound);
            //System.out.println("成绩上界：" + upperBound + " 起始位置: " + startPosition);
            // 查找upperBound对应的文件位置
            Long endPosition = findFloorPosition(root, lowerBound);
            //System.out.println("成绩下界：" + lowerBound + " 结束位置: " + endPosition);
            // 读取学生数据
            ScoreRangeResult result = new ScoreRangeResult();
            // 从startPosition开始读取，筛选在[minScore, maxScore]区间的学生
            if (startPosition != null) {
                readStudentsInRange(dataFileName, startPosition, endPosition, minScore, maxScore, result);
            }
            // 输出结果
            double averageScore = 0.0;
            if (!result.students.isEmpty()) {
                averageScore = result.totalChinese / result.students.size();
            }
            return new double[]{result.students.size(), averageScore};
        } catch (IOException e) {
            System.err.println("查询错误：" + e.getMessage());
            return null;
        }
    }

    // 读索引文件
    private static IndexNode readIndexTree(String indexFileName) throws IOException {
        try (FileInputStream fis = new FileInputStream(indexFileName);
             DataInputStream dis = new DataInputStream(fis)) {
            return readIndexNode(dis);
        }
    }

    // 递归读取节点
    private static IndexNode readIndexNode(DataInputStream dis) throws IOException {
        if (dis.available() <= 0) {
            return null;
        }

        boolean isValid = dis.readBoolean(); // 读取节点是否有效的标识
        if (!isValid) {
            // 空节点
            return null;
        }

        int score = dis.readInt();
        long filePosition = dis.readLong();

        IndexNode node = new IndexNode(score, filePosition);
        node.left = readIndexNode(dis);  // 递归读取左子树
        node.right = readIndexNode(dis); // 递归读取右子树

        return node;
    }

    // 查找floor值对应的位置（最大小于等于目标值的最大整数）
    private static Long findFloorPosition(IndexNode root, int targetScore) {
        IndexNode current = root;
        Long bestPosition = null;
        while (current != null) {
            if (current.score == targetScore) {
                return current.filePosition;
            } else if (current.score < targetScore) {
                bestPosition = current.filePosition;
                current = current.right;
            } else {
                current = current.left;
            }
        }
        return bestPosition;
    }

    // 查找ceil值对应的位置（最小大于等于目标值的最小整数）
    private static Long findCeilPosition(IndexNode root, int targetScore) {
        IndexNode current = root;
        Long bestPosition = null;
        while (current != null) {
            if (current.score == targetScore) {
                return current.filePosition;
            } else if (current.score > targetScore) {
                bestPosition = current.filePosition;
                current = current.left;
            } else {
                current = current.right;
            }
        }
        return bestPosition;
    }

    // 从startPosition开始读取数据，直到endPosition结束或者遇到超过maxScore的成绩
    private static void readStudentsInRange(String dataFileName, Long startPosition, Long endPosition,
                                          double minScore, double maxScore, ScoreRangeResult result) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(dataFileName, "r")) {
            long currentPosition = startPosition;
            // 移动指针
            raf.seek(currentPosition);

            // 读取学生数据直到遇到小于maxScore
            while (currentPosition < raf.length()) {
                // System.out.println("当前位置：" + currentPosition);
                byte[] buffer = new byte[20]; // 每个学生占20字节
                if (raf.read(buffer) == -1) {
                    break;
                }

                ByteBuffer bb = ByteBuffer.wrap(buffer);
                int id = bb.getInt();
                float chinese = bb.getFloat();
                float math = bb.getFloat();
                float english = bb.getFloat();
                float overall = bb.getFloat();
                // System.out.println("当前成绩：" + chinese);

                // 如果成绩低于minScore，立即停止（因为文件按成绩降序排列）
                if (chinese < minScore) {
                    break;
                }
                // 检查是否在查询区间内
                if (chinese >= minScore && chinese <= maxScore) {
                    Student student = new Student(id, chinese, math, english, overall);
                    result.students.add(student);
                    result.totalChinese += chinese;
                    // System.out.println("找到学生: ID=" + id + ", 语文=" + chinese); // 调试输出
                }

                currentPosition += buffer.length;
            }
        }
    }
}