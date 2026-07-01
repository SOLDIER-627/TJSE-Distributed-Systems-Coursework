package client;

import common.Student;
import dataprocessing.DataProcessor;
import storage.StorageNode;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * 主客户端类
 * 负责用户交互、数据分块、向存储节点发送数据块
 * 并提供查询接口
 */
public class Client {
    private DataProcessor dataProcessor;
    private Random random;
    private Map<Integer, StorageNode> storageNodes;
    
    public Client() {
        this.dataProcessor = new DataProcessor();
        this.random = new Random();
        this.storageNodes = new HashMap<>();
    }
    
    /**
     * 添加存储节点
     * @param nodeId 节点ID
     * @param storageNode 存储节点实例
     */
    public void addStorageNode(int nodeId, StorageNode storageNode) {
        storageNodes.put(nodeId, storageNode);
    }
    
    /**
     * 获取存储节点
     * @param nodeId 节点ID
     * @return 存储节点实例
     */
    public StorageNode getStorageNode(int nodeId) {
        return storageNodes.get(nodeId);
    }
    
    /**
     * 将数据分块并发送到存储节点
     * @param numNodes 存储节点数量
     */
    public void distributeDataBlocks(int numNodes) {
        System.out.println("开始分发数据块到" + numNodes + "个存储节点...");
        
        int blockCount = dataProcessor.getBlockCount();
        
        // 遍历所有数据块
        for (int k = 0; k < blockCount; k++) {
            // 随机选择一个存储节点n
            int n = random.nextInt(numNodes) + 1;
            
            // 获取数据块
            byte[] dataBlock = dataProcessor.getDataBlock(k);
            
            if (dataBlock != null) {
                System.out.println("数据块" + k + "将被发送到节点" + n);
                
                // 通过UDP将数据块发送到选定的节点n
                boolean primarySent = sendBlockViaUdp(n, dataBlock, k);
                if (!primarySent) {
                    System.err.println("警告: 数据块" + k + "发送到主节点" + n + "失败");
                }
                
                // 计算并存储到下一个节点(n+1) mod N
                // 注意：如果n+1超过了节点数量，则回到节点1
                int nextNode = (n % numNodes) + 1;
                
                System.out.println("数据块" + k + "还将被复制到节点" + nextNode);
                
                // 通过UDP将数据块发送到下一个节点
                boolean backupSent = sendBlockViaUdp(nextNode, dataBlock, k);
                if (!backupSent) {
                    System.err.println("警告: 数据块" + k + "发送到备份节点" + nextNode + "失败");
                }
            } else {
                System.err.println("获取数据块" + k + "失败");
            }
        }
        
        // 等待数据传输完成（增加等待时间以确保UDP传输完成）
        try {
            Thread.sleep(8000); // 增加到8秒确保大数据块传输完成
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        System.out.println("数据块分发完成");
    }
    
    /**
     * 通过UDP发送数据块到指定节点
     * @param targetNodeId 目标节点ID
     * @param dataBlock 数据块
     * @param blockId 数据块ID
     * @return 是否发送成功
     */
    private boolean sendBlockViaUdp(int targetNodeId, byte[] dataBlock, int blockId) {
        try {
            // 检查数据块大小
            if (dataBlock.length > 60000) {
                // 分段发送大数据块
                return sendBlockInSegments(targetNodeId, dataBlock, blockId);
            } else {
                // 直接发送小数据块，使用新的二进制格式
                return sendSingleUdpPacket(targetNodeId, dataBlock, blockId);
            }
        } catch (Exception e) {
            System.err.println("通过UDP发送数据块失败: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * 分段发送大数据块
     */
    private boolean sendBlockInSegments(int targetNodeId, byte[] dataBlock, int blockId) {
        try {
            int segmentSize = 60000; // 安全值，小于65K
            int totalSegments = (int) Math.ceil((double) dataBlock.length / segmentSize);
            
            // 发送分段，按顺序发送以避免乱序问题
            for (int segment = 0; segment < totalSegments; segment++) {
                int start = segment * segmentSize;
                int end = Math.min(start + segmentSize, dataBlock.length);
                int length = end - start;
                
                byte[] segmentData = new byte[length];
                System.arraycopy(dataBlock, start, segmentData, 0, length);
                
                // 发送分段，使用新的二进制格式
                boolean sent = sendSegmentViaUdpWithRetry(targetNodeId, blockId, segment, totalSegments, segmentData);
                if (!sent) {
                    System.err.println("发送数据块" + blockId + "的分段" + segment + "到节点" + targetNodeId + "失败");
                    return false;
                }
                
                // 添加小延迟以避免网络拥塞
                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            return true;
        } catch (Exception e) {
            System.err.println("分段发送数据块失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 发送单个UDP数据包（带重试机制）
     */
    private boolean sendSegmentViaUdpWithRetry(int targetNodeId, int blockId, int segment, int totalSegments, byte[] segmentData) {
        int maxRetries = 3;
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                DatagramSocket socket = new DatagramSocket();
                socket.setSoTimeout(5000); // 5秒超时
                
                // 使用简化格式：[targetNodeId(4字节)][blockId(4字节)][segment(4字节)][totalSegments(4字节)][dataSize(4字节)][data]
                ByteBuffer buffer = ByteBuffer.allocate(20 + segmentData.length);
                buffer.putInt(targetNodeId); // 目标节点ID
                buffer.putInt(blockId);
                buffer.putInt(segment);
                buffer.putInt(totalSegments);
                buffer.putInt(segmentData.length);
                buffer.put(segmentData);
                
                byte[] fullData = buffer.array();
                
                InetAddress address = InetAddress.getByName("localhost");
                int port = 6000 + targetNodeId;
                
                DatagramPacket packet = new DatagramPacket(fullData, fullData.length, address, port);
                socket.send(packet);
                socket.close();
                
//                System.out.println("通过UDP发送数据块" + blockId + "的分段" + segment + "/" + (totalSegments-1) + "到节点" + targetNodeId +
//                                 " (尝试次数: " + (attempt + 1) + ")");
                return true;
            } catch (Exception e) {
                System.err.println("第" + (attempt + 1) + "次尝试发送数据块" + blockId + "的分段" + segment + 
                                 "到节点" + targetNodeId + "失败: " + e.getMessage());
                if (attempt == maxRetries - 1) {
                    return false; // 最后一次尝试也失败了
                }
                
                // 等待一段时间后重试
                try {
                    Thread.sleep(100 * (attempt + 1)); // 递增延迟
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
        }
        return false;
    }
    
    /**
     * 发送单个UDP数据包
     */
    private boolean sendSingleUdpPacket(int targetNodeId, byte[] dataBlock, int blockId) {
        try {
            DatagramSocket socket = new DatagramSocket();
            InetAddress address = InetAddress.getByName("localhost");
            int targetPort = 6000 + targetNodeId;
            
            // 使用简化格式发送单个数据块
            // 格式：[targetNodeId(4字节)][blockId(4字节)][segment(4字节，固定为0)][totalSegments(4字节，固定为1)][dataSize(4字节)][data]
            ByteBuffer buffer = ByteBuffer.allocate(20 + dataBlock.length);
            buffer.putInt(targetNodeId); // 目标节点ID
            buffer.putInt(blockId);
            buffer.putInt(0); // segment
            buffer.putInt(1); // totalSegments
            buffer.putInt(dataBlock.length);
            buffer.put(dataBlock);
            
            byte[] message = buffer.array();
            
            DatagramPacket packet = new DatagramPacket(message, message.length, address, targetPort);
            socket.send(packet);
            socket.close();
            
            System.out.println("通过UDP发送数据块" + blockId + "到节点" + targetNodeId + "，大小：" + dataBlock.length + "字节");
            return true;
        } catch (Exception e) {
            System.err.println("通过UDP发送数据块失败: " + e.getMessage());
            return false;
        }
    }
    
    /**
     * 根据学号查询学生成绩（改进版）
     * @param studentId 学号
     */
    public void queryStudentGrade(int studentId) {
        System.out.println("开始查询学号" + studentId + "的成绩...");
        
        // 遍历所有存储节点查找学生记录
        boolean found = false;
        for (StorageNode node : storageNodes.values()) {
            Student student = node.queryStudentRecord(studentId);
            if (student != null) {
                System.out.println("在节点" + node.getNodeId() + "中找到学号为" + studentId + "的记录");
                System.out.println("查询结果:");
                System.out.println("学号: " + student.getId());
                System.out.println("语文: " + String.format("%.1f", student.getChinese()));
                System.out.println("数学: " + String.format("%.1f", student.getMath()));
                System.out.println("英语: " + String.format("%.1f", student.getEnglish()));
                System.out.println("综合: " + String.format("%.1f", student.getOverall()));
                found = true;
                break;
            }
        }
        
        if (!found) {
            System.out.println("未找到学号为" + studentId + "的学生成绩");
        }
    }
}