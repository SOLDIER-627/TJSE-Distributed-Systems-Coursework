package q2;

import java.io.*;
import java.net.*;
import java.util.Scanner;

public class client {
    // 服务器主机地址
    private static final String SERVER_HOST = "localhost";
    // 服务器端口号
    private static final int SERVER_PORT = 8888;

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        // 循环显示菜单，直到用户选择退出
        while (true) {
            System.out.println("\n=== 学生信息查询客户端 ===");
            System.out.println("1.按学号查询");
            System.out.println("2.按语文成绩区间查询");
            System.out.println("3.退出");
            System.out.print("请选择查询方式（输入数字）:");

            int choice = scanner.nextInt();

            switch (choice) {
                case 1:
                    queryById(scanner);
                    break;
                case 2:
                    queryByScoreRange(scanner);
                    break;
                case 3:
                    System.out.println("退出系统");
                    return;
                default:
                    System.out.println("无效选择");
            }
        }
    }


    private static void queryById(Scanner scanner) {
        System.out.print("请输入学号: ");
        int studentId = scanner.nextInt();

        try (Socket socket = new Socket(SERVER_HOST, SERVER_PORT);
             ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {
            // 发送查询请求
            QueryRequest request = new QueryRequest("BY_ID", String.valueOf(studentId), null);
            oos.writeObject(request);
            oos.flush();
            // 接收响应
            QueryResponse response = (QueryResponse) ois.readObject();
            // 输出结果
            System.out.println("服务器响应: " + response);
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("客户端错误: " + e.getMessage());
        }
    }

    private static void queryByScoreRange(Scanner scanner) {
        System.out.print("请输入第一个语文成绩: ");
        double score1 = scanner.nextDouble();
        System.out.print("请输入第二个语文成绩: ");
        double score2 = scanner.nextDouble();

        try (Socket socket = new Socket(SERVER_HOST, SERVER_PORT);
             ObjectOutputStream oos = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream ois = new ObjectInputStream(socket.getInputStream())) {
            // 发送查询请求
            QueryRequest request = new QueryRequest("BY_SCORE_RANGE",
                    String.valueOf(score1), String.valueOf(score2));
            oos.writeObject(request);
            oos.flush();
            // 接收响应
            QueryResponse response = (QueryResponse) ois.readObject();
            // 输出结果
            System.out.println("服务器响应: " + response);
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("客户端错误: " + e.getMessage());
        }
    }
}