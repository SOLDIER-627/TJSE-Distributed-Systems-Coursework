package q2;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class server2 {
    // 服务器监听端口
    private static final int PORT = 8888;
    // 创建线程池，限制最大线程数
    private static final ExecutorService threadPool = Executors.newFixedThreadPool(100);

    public static void main(String[] args) {
        try(ServerSocket serverSocket = new ServerSocket(PORT)){
            System.out.println("多线程服务器启动，监听端口：" + PORT);

            // 持续监听客户端连接
            while(true){
                // 等待并接受客户端连接
                Socket clientSocket = serverSocket.accept(); // 阻塞等待客户端连接
                System.out.println("客户端连接：" + clientSocket.getInetAddress() + ":" + clientSocket.getPort());

                // 为每个客户端创建新线程处理
                ClientHandler clientHandler = new ClientHandler(clientSocket);
                threadPool.execute(clientHandler); // 线程进入线程池等待执行
            }
        } catch(IOException e){
            System.err.println("服务器错误: " + e.getMessage());
        } finally {
            // 关闭线程池
            threadPool.shutdown();
        }
    }
}

// 客户端处理线程类
class ClientHandler implements Runnable {
    private Socket clientSocket;

    public ClientHandler(Socket socket) {
        this.clientSocket = socket;
    }

    @Override
    public void run() { // 当线程被调度执行时进入运行状态
        System.out.println("线程 " + Thread.currentThread().getName() + " 开始处理客户端请求");
        handleClient(clientSocket);
    }

    // 读取客户端发送的查询请求，处理并返回结果
    public void handleClient(Socket clientSocket) {
        // ObjectInputStream读取，ObjectOutputStream输出
        try(ObjectInputStream ois = new ObjectInputStream(clientSocket.getInputStream());
            ObjectOutputStream oos = new ObjectOutputStream(clientSocket.getOutputStream())) {
            // 读取客户端请求
            QueryRequest request = (QueryRequest) ois.readObject(); // 阻塞方法等待客户端发送数据
            System.out.println("线程 " + Thread.currentThread().getName() +
                    " 收到查询请求：" + request.getType());
            // 开始计时
            long startTime = System.currentTimeMillis();
            // 处理查询
            QueryResponse response = QueryProcessor.processQuery(request);
            // 发送响应给客户端
            oos.writeObject(response);
            oos.flush();
            // 结束计时并输出
            long endTime = System.currentTimeMillis();
            System.out.println("线程 " + Thread.currentThread().getName() + " 查询完成，耗时：" + (endTime - startTime) + "ms");
        } catch (IOException | ClassNotFoundException e) {
            System.err.println("处理客户端请求错误: " + e.getMessage());
        } finally {
            // 确保Socket被关闭
            try {
                clientSocket.close();
                System.out.println("客户端连接关闭: " + clientSocket.getInetAddress());
            } catch (IOException e) {
                System.err.println("Socket关闭失败: " + e.getMessage());
            }
        }
    }
}
