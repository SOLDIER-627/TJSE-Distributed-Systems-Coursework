package q2;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;

public class server1 {
    // 服务器监听端口
    private static final int PORT = 8888;

    public static void main(String[] args) {
        try(ServerSocket serverSocket = new ServerSocket(PORT)){
            System.out.println("服务器启动，监听端口："+PORT);
            // 持续监听客户端连接
            while(true){
                // 等待并接受客户端连接
                Socket clientSocket = serverSocket.accept(); // 阻塞等待客户端连接
                System.out.println("客户端连接：" + clientSocket.getInetAddress() + ":" + clientSocket.getPort());
                handleClient(clientSocket);
            }
        }catch(IOException e){
            System.err.println("服务器错误"+e.getMessage());
        }
    }


    // 读取客户端发送的查询请求，处理并返回结果
    public static void handleClient(Socket clientSocket){
        // ObjectInputStream读取，ObjectOutputStream输出
        try(ObjectInputStream ois = new ObjectInputStream(clientSocket.getInputStream());
            ObjectOutputStream oos = new ObjectOutputStream(clientSocket.getOutputStream())){
            // 读取客户端请求
            QueryRequest request = (QueryRequest) ois.readObject(); // 阻塞方法等待客户端发送数据
            System.out.println("收到查询请求："+request.getType());
            // 开始计时
            long startTime = System.currentTimeMillis();
            // 处理查询
            QueryResponse response = QueryProcessor.processQuery(request);
            // 发送响应给客户端
            oos.writeObject(response);
            oos.flush();
            // 结束计时并输出
            long endTime = System.currentTimeMillis();
            System.out.println("查询完成，耗时："+(endTime-startTime)+"ms\n");
        } catch (IOException | ClassNotFoundException e) {
        System.err.println("处理客户端请求错误: " + e.getMessage());
        } finally { // 确保Socket被关闭
            try {
                clientSocket.close();
            } catch (IOException e) {
                System.err.println("Socket关闭失败" + e.getMessage());
            }
        }
    }
}

