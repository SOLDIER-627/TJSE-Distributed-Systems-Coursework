package storage;

import common.Student;

import java.io.*;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * 存储节点类
 * 负责接收和存储数据块，维护索引文件和数据文件
 * 同时参与成员管理服务
 */
public class StorageNode {
    private int nodeId;
    private static final String STUDENT_ID = "2354100"; // 我的学号
    private String dataFileName;
    private String indexFileName;
    private RandomAccessFile dataFile;
    private RandomAccessFile indexFile;
    private FileChannel dataChannel;
    private FileChannel indexChannel;
    private DatagramSocket dataSocket; // 用于接收UDP数据的socket
    private int udpPort; // UDP端口
    private volatile boolean running = false; // 控制UDP接收线程的运行状态
    
    // 分段数据缓冲区
    private Map<Integer, List<byte[]>> segmentBuffers = new ConcurrentHashMap<>();
    private Map<Integer, Integer> segmentCounts = new ConcurrentHashMap<>();
    
    // 内存中的索引映射，用于快速查找
    private ConcurrentHashMap<Integer, BlockIndex> indexMap;
    
    public StorageNode(int nodeId) {
        this.nodeId = nodeId;
        this.indexMap = new ConcurrentHashMap<>();
        // 设置UDP端口，使用6000以上的端口避免与成员服务冲突
        this.udpPort = 6000 + nodeId;
        initializeFiles();
        startUdpReceiver();
    }
    
    /**
     * 初始化数据文件和索引文件
     */
    private void initializeFiles() {
        try {
            // 创建数据文件和索引文件的文件名
            // 格式为：2354100-hw3-n.dat 和 2354100-hw3-n.idx
            dataFileName = String.format("%s-hw3-%d.dat", STUDENT_ID, nodeId);
            indexFileName = String.format("%s-hw3-%d.idx", STUDENT_ID, nodeId);
            
            // 删除已存在的文件，确保每次运行都是全新的状态
            File dataFileToDelete = new File(dataFileName);
            File indexFileToDelete = new File(indexFileName);
            
            if (dataFileToDelete.exists()) {
                dataFileToDelete.delete();
            }
            
            if (indexFileToDelete.exists()) {
                indexFileToDelete.delete();
            }
            
            // 创建或打开数据文件
            dataFile = new RandomAccessFile(dataFileName, "rw");
            dataChannel = dataFile.getChannel();
            
            // 创建或打开索引文件
            indexFile = new RandomAccessFile(indexFileName, "rw");
            indexChannel = indexFile.getChannel();
            
            // 加载现有索引到内存
            loadIndexFromFile();
        } catch (IOException e) {
            System.err.println("初始化存储节点文件失败: " + e.getMessage());
        }
    }
    
    /**
     * 启动UDP数据接收线程
     */
    private void startUdpReceiver() {
        try {
            dataSocket = new DatagramSocket(udpPort);
            running = true;
            
            // 启动UDP接收线程
            Thread udpThread = new Thread(this::receiveUdpData);
            udpThread.setDaemon(true);
            udpThread.start();
            
            System.out.println("存储节点" + nodeId + " UDP接收器已在端口" + udpPort + "启动");
        } catch (Exception e) {
            System.err.println("存储节点" + nodeId + " UDP接收器启动失败: " + e.getMessage());
        }
    }
    
    /**
     * UDP数据接收方法
     */
    private void receiveUdpData() {
        byte[] buffer = new byte[65536]; // 64KB缓冲区
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                dataSocket.receive(packet);
                
                System.out.println("存储节点" + nodeId + "接收到UDP数据包，长度：" + packet.getLength());
                
                // 直接处理二进制数据
                processBinaryMessage(packet.getData(), packet.getLength());
            } catch (IOException e) {
                if (running) {
                    System.err.println("存储节点" + nodeId + " UDP接收异常: " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * 处理二进制消息
     */
    private void processBinaryMessage(byte[] data, int length) {
        try {
            System.out.println("存储节点" + nodeId + "开始处理长度为" + length + "的数据包");
            
            // 检查是否是分段数据（至少16字节头部）
            if (length >= 20) { // 增加4字节目标节点ID
                ByteBuffer headerBuffer = ByteBuffer.wrap(data, 0, 4);
                int targetNodeId = headerBuffer.getInt();
                
                System.out.println("存储节点" + nodeId + "解析到目标节点ID：" + targetNodeId);
                
                // 验证是否是发给本节点的数据
                if (targetNodeId != this.nodeId) {
                    // 不是发给本节点的数据，忽略
                    System.out.println("存储节点" + nodeId + "忽略不是发给本节点的数据包（目标节点：" + targetNodeId + "）");
                    return;
                }
                
                // 检查是否是BLOCK_SEG开头的文本消息（旧格式）
                String headerStr = new String(data, 4, Math.min(10, length-4));
                if (headerStr.startsWith("BLOCK_SEG")) {
                    // 处理旧格式文本消息
                    System.out.println("存储节点" + nodeId + "检测到旧格式文本消息");
                    processSegmentMessageOldFormat(new String(data, 4, length-4), data, length);
                    return;
                }
            }
            
            // 处理新格式二进制消息 (包含目标节点ID)
            if (length >= 20) { // 4字节目标节点ID + 16字节原始头部
                ByteBuffer buffer = ByteBuffer.wrap(data, 4, 16); // 跳过目标节点ID
                int blockId = buffer.getInt();
                int segment = buffer.getInt();
                int totalSegments = buffer.getInt();
                int dataSize = buffer.getInt();
                
                System.out.println("存储节点" + nodeId + "解析到数据包信息：blockId=" + blockId + 
                                  ", segment=" + segment + ", totalSegments=" + totalSegments + 
                                  ", dataSize=" + dataSize);
                
                // 验证数据长度
                if (20 + dataSize <= length) {
                    byte[] segmentData = new byte[dataSize];
                    System.arraycopy(data, 20, segmentData, 0, dataSize);
                    
                    // 处理分段数据
                    processSegment(blockId, segment, totalSegments, segmentData);
                } else {
                    System.err.println("存储节点" + nodeId + " 数据包长度不匹配，期望：" + (20 + dataSize) + "，实际：" + length);
                }
            }
        } catch (Exception e) {
            System.err.println("存储节点" + nodeId + " 处理二进制消息失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 处理旧格式文本消息（为了兼容性保留）
     */
    private void processSegmentMessageOldFormat(String header, byte[] data, int length) {
        try {
            // 解析头部信息: BLOCK_SEG:blockId:segment:totalSegments:size
            String[] parts = header.split(":");
            if (parts.length >= 6) {
                int blockId = Integer.parseInt(parts[1]);
                int segment = Integer.parseInt(parts[2]);
                int totalSegments = Integer.parseInt(parts[3]);
                int dataSize = Integer.parseInt(parts[4]);
                
                // 计算实际数据段的起始位置（需要考虑目标节点ID的4字节偏移）
                int headerLength = 4 + header.length() + 1; // 4字节目标节点ID + header长度 + 1字节分隔符 ':'
                
                // 确保不会越界
                if (headerLength + dataSize <= data.length) {
                    // 提取实际数据段
                    byte[] segmentData = new byte[dataSize];
                    System.arraycopy(data, headerLength, segmentData, 0, dataSize);
                    
                    // 处理分段数据
                    processSegment(blockId, segment, totalSegments, segmentData);
                } else {
                    System.err.println("存储节点" + nodeId + " 数据包长度不匹配，丢弃分段消息");
                }
            }
        } catch (Exception e) {
            System.err.println("存储节点" + nodeId + " 处理分段消息失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 处理分段数据
     */
    public void processSegment(int blockId, int segment, int totalSegments, byte[] segmentData) {
        try {
            // 确保缓冲区存在
            if (!segmentBuffers.containsKey(blockId)) {
                List<byte[]> segments = new ArrayList<>();
                segmentBuffers.put(blockId, segments);
            }
            
            segmentCounts.putIfAbsent(blockId, totalSegments);
            
            List<byte[]> segments = segmentBuffers.get(blockId);
            
            // 确保列表大小足够
            while (segments.size() < totalSegments) {
                segments.add(null);
            }
            
            // 存储分段（如果尚未接收）
            if (segments.get(segment) == null) {
                segments.set(segment, segmentData);
                System.out.println("存储节点" + nodeId + "已接收数据块" + blockId + "的分段" + segment + "/" + (totalSegments-1));
            } else {
                System.out.println("存储节点" + nodeId + "已忽略重复的数据块" + blockId + "的分段" + segment);
            }
            
            // 检查是否所有分段都收到
            if (isAllSegmentsReceived(blockId)) {
                System.out.println("存储节点" + nodeId + "已接收数据块" + blockId + "的所有分段，准备重组");
                
                // 重组完整数据块
                byte[] fullData = reassembleBlock(blockId);
                
                if (fullData != null) {
                    // 存储到文件
                    storeDataBlock(fullData, blockId);
                    
                    // 清理缓冲区
                    segmentBuffers.remove(blockId);
                    segmentCounts.remove(blockId);
                    
                    System.out.println("节点" + nodeId + "已完成数据块" + blockId + "的接收和存储");
                } else {
                    System.err.println("存储节点" + nodeId + "重组数据块" + blockId + "失败");
                }
            } else {
                // 显示当前接收进度
                int receivedCount = 0;
                for (byte[] seg : segments) {
                    if (seg != null) receivedCount++;
                }
                System.out.println("存储节点" + nodeId + "数据块" + blockId + "接收进度: " + receivedCount + "/" + totalSegments);
            }
        } catch (Exception e) {
            System.err.println("存储节点" + nodeId + " 处理分段数据失败: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    /**
     * 检查是否所有分段都已接收
     */
    private boolean isAllSegmentsReceived(int blockId) {
        List<byte[]> segments = segmentBuffers.get(blockId);
        if (segments == null) return false;
        
        int totalSegments = segmentCounts.getOrDefault(blockId, 0);
        if (segments.size() < totalSegments) return false;
        
        for (int i = 0; i < totalSegments; i++) {
            if (segments.get(i) == null) {
                return false;
            }
        }
        
        return true;
    }
    
    /**
     * 重组数据块
     */
    private byte[] reassembleBlock(int blockId) {
        List<byte[]> segments = segmentBuffers.get(blockId);
        if (segments == null) {
            System.err.println("存储节点" + nodeId + "重组数据块" + blockId + "失败：未找到分段缓冲区");
            return null;
        }
        
        // 验证所有分段都不为空
        for (int i = 0; i < segments.size(); i++) {
            if (segments.get(i) == null) {
                System.err.println("存储节点" + nodeId + "重组数据块" + blockId + "失败：分段" + i + "缺失");
                return null;
            }
        }
        
        // 计算总大小
        int totalSize = 0;
        for (byte[] segment : segments) {
            if (segment != null) {
                totalSize += segment.length;
            }
        }
        
        // 重组数据
        byte[] fullData = new byte[totalSize];
        int offset = 0;
        for (byte[] segment : segments) {
            if (segment != null) {
                System.arraycopy(segment, 0, fullData, offset, segment.length);
                offset += segment.length;
            }
        }
        
        System.out.println("存储节点" + nodeId + "成功重组数据块" + blockId + "，总大小：" + totalSize + "字节");
        return fullData;
    }
    
    /**
     * 从索引文件加载索引到内存
     */
    private void loadIndexFromFile() {
        try {
            // 如果索引文件存在且不为空，则加载索引
            if (indexFile.length() > 0) {
                indexFile.seek(0);
                while (indexFile.getFilePointer() < indexFile.length()) {
                    // 读取三元组<k, ptr, size>
                    int blockId = indexFile.readInt();      // k: 数据块编号
                    long pointer = indexFile.readLong();    // ptr: 数据块在数据文件中的起点指针位置
                    int size = indexFile.readInt();         // size: 数据块的实际大小
                    
                    indexMap.put(blockId, new BlockIndex(blockId, pointer, size));
                }
            }
        } catch (IOException e) {
            System.err.println("加载索引失败: " + e.getMessage());
        }
    }
    
    /**
     * 启动守护进程（用于模拟分布式成员服务）
     */
    public void startDaemon() {
        System.out.println("存储节点" + nodeId + "守护进程已启动");
        // 在实际实现中，这里会启动成员服务的后台线程
        // 但由于我们是在单进程环境中模拟，这里只是简单地保持线程运行
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(5000); // 每5秒检查一次
                // 可以在这里添加定期检查逻辑
            }
        } catch (InterruptedException e) {
            System.out.println("存储节点" + nodeId + "守护进程被中断");
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 接收来自客户端的数据块
     * @param dataBlock 数据块字节数组
     * @param blockId 数据块ID
     */
    public void receiveDataBlock(byte[] dataBlock, int blockId) {
        // 调用存储方法将数据块存储到文件中
        storeDataBlock(dataBlock, blockId);
    }
    
    /**
     * 将数据块存储到文件中
     * 存储节点收到编号为k的数据块后，维护两个文件：
     * 1. 2354100-hw3-n.dat：顺序插入收到的每个数据块
     * 2. 2354100-hw3-n.idx：保存三元组<k, ptr, size>
     * 
     * @param dataBlock 数据块字节数组
     * @param blockId 数据块ID
     */
    public synchronized void storeDataBlock(byte[] dataBlock, int blockId) {
        try {
            // 获取数据文件末尾位置作为写入位置（ptr）
            long pointer = dataFile.length();
            int size = dataBlock.length;
            
            // 在数据文件末尾追加数据块
            // 文件"2354100-hw3-n.dat"负责顺序插入收到的每个数据块
            dataFile.seek(pointer);
            dataFile.write(dataBlock);
            
            // 更新内存中的索引
            BlockIndex blockIndex = new BlockIndex(blockId, pointer, size);
            indexMap.put(blockId, blockIndex);
            
            // 将索引信息写入索引文件
            // 文件"2354100-hw3-n.idx"负责保存三元组内容：<k, ptr, size>
            indexFile.seek(indexFile.length());
            indexFile.writeInt(blockId);    // k: 数据块编号
            indexFile.writeLong(pointer);   // ptr: 数据块在数据文件中的起点指针位置
            indexFile.writeInt(size);       // size: 数据块的实际大小
            
            // 确保数据写入磁盘
            indexFile.getFD().sync();
            dataFile.getFD().sync();
            
            // 计算数据块中包含的学生记录数
            int recordSize = 20;
            int recordCount = size / recordSize;
            
            System.out.println("节点" + nodeId + "成功存储数据块" + blockId + 
                             "，大小：" + size + "字节，位置：" + pointer +
                             "，包含学生记录数：" + recordCount);
        } catch (IOException e) {
            System.err.println("存储节点" + nodeId + "存储数据块" + blockId + "失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据数据块ID查询数据块
     * @param blockId 数据块ID
     * @return 数据块内容
     */
    public byte[] retrieveDataBlock(int blockId) {
        BlockIndex index = indexMap.get(blockId);
        if (index == null) {
            System.err.println("未找到数据块: " + blockId);
            return null;
        }
        
        try {
            // 定位到数据块位置并读取
            dataFile.seek(index.pointer);
            byte[] data = new byte[index.size];
            dataFile.readFully(data);
            return data;
        } catch (IOException e) {
            System.err.println("读取数据块失败: " + e.getMessage());
            return null;
        }
    }
    
    /**
     * 根据学号查询学生记录（针对存储在此节点上的数据块）
     * @param studentId 学号
     * @return 学生记录
     */
    public Student queryStudentRecord(int studentId) {
        // 遍历所有数据块查找学生记录
        for (int blockId : indexMap.keySet()) {
            Student student = queryStudentRecordInBlock(studentId, blockId);
            if (student != null) {
                return student;
            }
        }
        return null;
    }
    
    /**
     * 在指定数据块中根据学号查询学生记录
     * @param studentId 学号
     * @param blockId 数据块ID
     * @return 学生记录
     */
    private Student queryStudentRecordInBlock(int studentId, int blockId) {
        // 首先获取数据块
        byte[] dataBlock = retrieveDataBlock(blockId);
        if (dataBlock == null) {
            System.out.println("节点" + nodeId + ": 数据块" + blockId + "为空");
            return null;
        }
        
//        // 打印数据块的前几个字节用于调试
//        System.out.println("节点" + nodeId + "数据块" + blockId + "大小: " + dataBlock.length + "字节");
//        if (dataBlock.length > 0) {
//            System.out.print("前8字节(16进制): ");
//            for (int i = 0; i < Math.min(8, dataBlock.length); i++) {
//                System.out.printf("%02X ", dataBlock[i]);
//            }
//            System.out.println();
//        }
        
        // 在数据块中查找指定学号的学生记录
        // 每个学生记录20字节 (5个字段，每个4字节)
        int recordSize = 20; 
        
        try {
            // 检查数据块是否足够大以包含至少一条记录
            if (dataBlock.length < recordSize) {
                return null;
            }

            // 计算数据块中可能包含的学生记录数
            int maxRecords = dataBlock.length / recordSize;
            
            // 遍历数据块中的记录
            for (int i = 0; i < maxRecords; i++) {
                int offset = i * recordSize;
                
                // 从字节数组中提取学生ID
                ByteBuffer bb = ByteBuffer.wrap(dataBlock, offset, 4);
                bb.order(java.nio.ByteOrder.BIG_ENDIAN);
                int currentStudentId = bb.getInt();
                
//                // 调试：打印前几条记录
//                if (i < 3) {
//                    ByteBuffer chineseBB = ByteBuffer.wrap(dataBlock, offset + 4, 4);
//                    chineseBB.order(java.nio.ByteOrder.BIG_ENDIAN);
//                    float chinese = chineseBB.getFloat();
//                    System.out.println("  记录" + i + ": 学号=" + currentStudentId + ", 语文=" + chinese);
//                }
                
                if (currentStudentId == studentId) {
                    // 找到匹配的学生记录
                    ByteBuffer chineseBB = ByteBuffer.wrap(dataBlock, offset + 4, 4);
                    chineseBB.order(java.nio.ByteOrder.BIG_ENDIAN);
                    float chinese = chineseBB.getFloat();
                    
                    ByteBuffer mathBB = ByteBuffer.wrap(dataBlock, offset + 8, 4);
                    mathBB.order(java.nio.ByteOrder.BIG_ENDIAN);
                    float math = mathBB.getFloat();
                    
                    ByteBuffer englishBB = ByteBuffer.wrap(dataBlock, offset + 12, 4);
                    englishBB.order(java.nio.ByteOrder.BIG_ENDIAN);
                    float english = englishBB.getFloat();
                    
                    ByteBuffer overallBB = ByteBuffer.wrap(dataBlock, offset + 16, 4);
                    overallBB.order(java.nio.ByteOrder.BIG_ENDIAN);
                    float overall = overallBB.getFloat();
                    
                    System.out.println("在节点" + nodeId + "数据块" + blockId + "中找到学号" + studentId);
                    return new Student(currentStudentId, chinese, math, english, overall);
                }
            }
        } catch (Exception e) {
            System.err.println("解析学生记录失败: " + e.getMessage());
            e.printStackTrace();
        }
        
        return null;
    }

    /**
     * 关闭存储节点，释放资源
     */
    public void shutdown() {
        running = false;
        try {
            if (dataSocket != null && !dataSocket.isClosed()) {
                dataSocket.close();
            }
            if (dataChannel != null) dataChannel.close();
            if (indexChannel != null) indexChannel.close();
            if (dataFile != null) dataFile.close();
            if (indexFile != null) indexFile.close();
        } catch (IOException e) {
            System.err.println("关闭存储节点资源失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取节点ID
     * @return 节点ID
     */
    public int getNodeId() {
        return nodeId;
    }
    
    /**
     * 获取节点上存储的数据块信息
     * @return 数据块ID集合
     */
    public Set<Integer> getStoredBlockIds() {
        return new HashSet<>(indexMap.keySet());
    }


    /**
     * 数据块索引信息类
     * 用于表示索引文件中保存的三元组<k, ptr, size>
     */
    private static class BlockIndex {
        int blockId;     // k: 数据块编号
        long pointer;    // ptr: 数据块在数据文件中的起点指针位置
        int size;        // size: 数据块的实际大小
        
        BlockIndex(int blockId, long pointer, int size) {
            this.blockId = blockId;
            this.pointer = pointer;
            this.size = size;
        }
    }
}