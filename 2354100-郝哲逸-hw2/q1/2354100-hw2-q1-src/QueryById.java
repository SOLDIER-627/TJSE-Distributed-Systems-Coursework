package q1;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.Scanner;

public class QueryById {
    private  static final int SIZE = 20; // 每个学生占20字节
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.print("请输入学号：");
        int studentId = scanner.nextInt();
        queryStudentById(studentId);
    }

    public static long queryStudentById(int studentId) {
        long start_time = System.currentTimeMillis();
        String filename = "2354100-hw2.dat1";
        // 随机访问文件读取
        try(RandomAccessFile raf = new RandomAccessFile(filename, "r")){
            // 计算位置
            long position = (long) (studentId - 1) * SIZE;
            // 检查边界
            if(position < 0 || position >= raf.length()){
                System.out.println("学号不存在");
                return -1;
            }
            // 定位并读取输出
            raf.seek(position);
            byte[] buffer = new byte[SIZE];
            raf.read(buffer);
            // 解析
            ByteBuffer bb = ByteBuffer.wrap(buffer);
            int id = bb.getInt();
            float chinese = bb.getFloat();
            float math = bb.getFloat();
            float english = bb.getFloat();
            float overall = bb.getFloat();
            // 输出
            System.out.printf("语文：%.1f ", chinese);
            System.out.printf("数学：%.1f ", math);
            System.out.printf("英语：%.1f ", english);
            System.out.printf("综合：%.1f \n", overall);
        } catch (IOException e) {
            System.err.println("查询错误：" + e.getMessage());
            return -1;
        }
        long end_time = System.currentTimeMillis();
        long time_cost = end_time - start_time;
        System.out.println("查询学号" + studentId + "完成，耗时：" + time_cost + "ms");
        return time_cost;
    }

    public static Student queryStudentByIdOnSocket(int studentId) {
        String filename = "2354100-hw2.dat1";
        int id;
        float chinese;
        float math;
        float english;
        float overall;
        // 随机访问文件读取
        try(RandomAccessFile raf = new RandomAccessFile(filename, "r")){
            // 计算位置
            long position = (long) (studentId - 1) * SIZE;
            // 检查边界
            if(position < 0 || position >= raf.length()){
                System.out.println("学号不存在");
                return null;
            }
            // 定位并读取输出
            raf.seek(position);
            byte[] buffer = new byte[SIZE];
            raf.read(buffer);
            // 解析
            ByteBuffer bb = ByteBuffer.wrap(buffer);
            id = bb.getInt();
            chinese = bb.getFloat();
            math = bb.getFloat();
            english = bb.getFloat();
            overall = bb.getFloat();
        } catch (IOException e) {
            System.err.println("查询错误：" + e.getMessage());
            return null;
        }
        return new Student(id, chinese, math, english, overall);
    }
}
