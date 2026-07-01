package dataprocessing;

import common.Student;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据处理器类
 * 负责读取和处理已有的成绩数据文件 "2354100-hw2.dat1"
 * 提供数据分块和查询功能
 */
public class DataProcessor {
    private static final String DATA_FILE = "2354100-hw2.dat1";
    private static final int RECORD_SIZE = 20; // 每个学生记录占20字节(5个float，每个4字节)
    private static final int BLOCK_SIZE = 1024 * 1024; // 1024KB
    private List<Student> students;
    
    public DataProcessor() {
        this.students = new ArrayList<>();
    }
    
    /**
     * 根据学号查询学生成绩
     * @param studentId 学号
     * @return 学生成绩信息
     */
    public Student queryByStudentId(int studentId) {
        long startTime = System.currentTimeMillis();
        
        // 检查学号范围
        if (studentId < 1 || studentId > 131072) {
            System.out.println("学号应在1-131072范围内");
            return null;
        }
        
        try {
            // 尝试从资源目录读取
            ClassLoader classLoader = getClass().getClassLoader();
            InputStream inputStream = classLoader.getResourceAsStream(DATA_FILE);
            
            if (inputStream == null) {
                // 尝试从文件系统中读取
                File dataFile = new File(DATA_FILE);
                if (!dataFile.exists()) {
                    System.err.println("无法找到数据文件: " + DATA_FILE);
                    return null;
                }
                inputStream = new FileInputStream(dataFile);
            }
            
            // 使用RandomAccessFile的方式处理InputStream
            // 由于我们不能直接对InputStream进行随机访问，我们需要将其转换为可随机访问的形式
            File tempFile = File.createTempFile("temp-dat1", ".tmp");
            tempFile.deleteOnExit();
            
            try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                byte[] buffer = new byte[1024];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                }
            }
            
            // 现在我们可以对临时文件进行随机访问
            try (RandomAccessFile raf = new RandomAccessFile(tempFile, "r")) {
                // 计算位置
                long position = (long) (studentId - 1) * RECORD_SIZE;
                
                // 检查边界
                if (position < 0 || position >= raf.length()) {
                    System.out.println("学号不存在");
                    return null;
                }
                
                // 定位并读取
                raf.seek(position);
                byte[] recordBuffer = new byte[RECORD_SIZE];
                raf.read(recordBuffer);
                
                // 解析数据
                ByteBuffer bb = ByteBuffer.wrap(recordBuffer);
                bb.order(java.nio.ByteOrder.BIG_ENDIAN);
                int id = bb.getInt();
                float chinese = bb.getFloat();
                float math = bb.getFloat();
                float english = bb.getFloat();
                float overall = bb.getFloat();
                
                long endTime = System.currentTimeMillis();
                System.out.println("查询学号" + studentId + "完成，耗时：" + (endTime - startTime) + "ms");
                
                return new Student(id, chinese, math, english, overall);
            }
        } catch (IOException e) {
            System.err.println("查询错误：" + e.getMessage());
            return null;
        }
    }
    
    /**
     * 将数据文件按固定大小分块
     * @param blockIndex 块索引
     * @return 数据块字节数组
     */
    public byte[] getDataBlock(int blockIndex) {
        try {
            File dataFile = new File(DATA_FILE);
            if (!dataFile.exists()) {
                System.err.println("无法找到数据文件: " + DATA_FILE);
                return null;
            }
            
            try (RandomAccessFile raf = new RandomAccessFile(dataFile, "r")) {
                long fileSize = raf.length();
                
                // 确保从记录边界开始读取
                // 每个数据块应包含整数条记录，而不是固定字节数
                int recordsPerBlock = BLOCK_SIZE / RECORD_SIZE; // 每块记录数
                long recordStart = (long) blockIndex * recordsPerBlock; // 起始记录索引
                long blockStart = recordStart * RECORD_SIZE; // 起始字节位置
                
                // 检查是否超出文件范围
                if (blockStart >= fileSize) {
                    return null;
                }
                
                // 计算实际读取大小（确保不超过文件末尾）
                long maxReadSize = fileSize - blockStart;
                int readSize = Math.min(BLOCK_SIZE, (int) maxReadSize);
                
                // 确保读取大小是记录大小的整数倍
                readSize = (readSize / RECORD_SIZE) * RECORD_SIZE;
                
                // 定位到数据块起始位置
                raf.seek(blockStart);
                
                // 读取数据块
                byte[] buffer = new byte[readSize];
                raf.readFully(buffer);
                
                System.out.println("读取数据块" + blockIndex + ": 从记录#" + recordStart + 
                                 "开始, 字节位置=" + blockStart + ", 大小=" + readSize + "字节");
                
                return buffer;
            }
        } catch (IOException e) {
            System.err.println("读取数据块错误：" + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }
    
    /**
     * 获取数据块数量
     * @return 数据块总数
     */
    public int getBlockCount() {
        try {
            // 尝试从资源目录读取
            ClassLoader classLoader = getClass().getClassLoader();
            InputStream inputStream = classLoader.getResourceAsStream(DATA_FILE);
            
            if (inputStream == null) {
                // 尝试从文件系统中读取
                File dataFile = new File(DATA_FILE);
                if (!dataFile.exists()) {
                    System.err.println("无法找到数据文件: " + DATA_FILE);
                    return 0;
                }
                inputStream = new FileInputStream(dataFile);
            }
            
            // 计算文件大小
            long fileSize = 0;
            byte[] buffer = new byte[1024];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                fileSize += bytesRead;
            }
            
            // 计算块数
            return (int) Math.ceil((double) fileSize / BLOCK_SIZE);
        } catch (IOException e) {
            System.err.println("计算数据块数量错误：" + e.getMessage());
            return 0;
        }
    }
    
    /**
     * 根据学号计算所在的数据块ID
     * @param studentId 学号
     * @return 数据块ID
     */
    public int calculateBlockIdForStudent(int studentId) {
        if (studentId < 1) {
            return -1;
        }
        
        // 每个学生记录占20字节
        // 数据块大小是1024*1024字节
        // 计算学号在文件中的字节位置
        long bytePosition = (long) (studentId - 1) * RECORD_SIZE;
        
        // 计算属于哪个数据块
        int blockId = (int) (bytePosition / BLOCK_SIZE);
        
        return blockId;
    }
}