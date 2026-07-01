package q1;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

// 生成txt，dat
public class GenerateFile {
    private static final int Student_num = 512 * 32 * 8;
    private static final Random random = new Random();
    private static List<Student> students;

    public static void main(String[] args) {
        // 初始化
        initializeStudents();
        // 生成文件
        generate_txt();
        generateBinaryData();
        generateSortedBinaryData();
        generateIndexFile();
    }

    /* 初始化 */
    private static void initializeStudents() {
        students = new ArrayList<>();
        random.setSeed(114514);
        for(int i = 1; i <= Student_num; i++){
            students.add(generateStudent(i));
        }
    }

    /* 生成txt */
    public static long generate_txt(){
        long start_time = System.currentTimeMillis();
        String filename = "2354100-hw2.txt";
        // 写入文件
        try (FileWriter writer = new FileWriter(filename)){
            for(Student student : students){
                writer.write(student.toString()+"\n");
            }
        } catch (IOException e) {
            System.err.println("文件写入错误"+e.getMessage());
            return -1;
        }
        // 统计时间
        long end_time = System.currentTimeMillis();
        long time_cost = end_time - start_time;
        System.out.println("生成"+filename+"完成，耗时："+time_cost+"ms");
        return time_cost;
    }

    // 生成单个学生数据
    private static Student generateStudent(int id){
        float chinese = generateGaussianScore();
        float math = generateGaussianScore();
        float english = generateGaussianScore();
        float overall = generateGaussianScore();
        return new Student(id, chinese, math, english, overall);
    }
    // 高斯分布的（0.0-100.0）
    private static float generateGaussianScore(){
        double score;
        do{
            // 均值70，标准差20
            score = random.nextGaussian() * 20 + 70;
        }while(score<0 || score>100);
        // 保留1位，转为float
        return Float.parseFloat(String.format("%.1f", score));
    }

    /* 生成dat1 */
    public static long generateBinaryData(){
        long start_time = System.currentTimeMillis();
        String filename = "2354100-hw2.dat1";
        // 写入文件
        try (FileOutputStream fos = new FileOutputStream(filename);
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {
            // BufferedOutputStream缓冲写入，避免直接写入磁盘，加快速度
            for(Student student : students){
                byte[] studentBytes = studentToByteArray(student);
                bos.write(studentBytes);
            }
            bos.flush();
        } catch (IOException e) {
            System.err.println("二进制文件写入错误: " + e.getMessage());
            return -1;
        }
        // 统计时间
        long end_time = System.currentTimeMillis();
        long time_cost = end_time - start_time;
        System.out.println("生成"+filename+"完成，耗时："+time_cost+"ms");
        return time_cost;
    }

    private static byte[] studentToByteArray(Student student) {
        // 创建ByteBuffer，20字节（5 * 4字节）
        ByteBuffer buffer = ByteBuffer.allocate(20);
        // 按顺序写入5个字段
        buffer.putInt(student.getId());
        buffer.putFloat(student.getChinese());
        buffer.putFloat(student.getMath());
        buffer.putFloat(student.getEnglish());
        buffer.putFloat(student.getOverall());
        return buffer.array();
    }

    /* 生成dat2 merge sort */
    public static long generateSortedBinaryData(){
        long start_time = System.currentTimeMillis();
        String filename = "2354100-hw2.dat2";
        // 复制原始数据
        List<Student> sortedStudents = new ArrayList<>(students);
        // merge sort
        mergeSort(sortedStudents, 0, sortedStudents.size() - 1);
        // 写入文件，和上面方法一样
        try(FileOutputStream fos = new FileOutputStream(filename);
            BufferedOutputStream bos = new BufferedOutputStream(fos)){
            for(Student student : sortedStudents){
                byte[] studentBytes = studentToByteArray(student);
                bos.write(studentBytes);
            }
            bos.flush();
        } catch(IOException e){
            System.err.println("排序二进制文件写入错误: " + e.getMessage());
            return -1;
        }
        // 统计时间
        long end_time = System.currentTimeMillis();
        long time_cost = end_time - start_time;
        System.out.println("生成"+filename+"完成，耗时："+time_cost+"ms");
        return time_cost;
    }
    // merge sort
    public static void mergeSort(List<Student> list,int left,int right){
        if(left < right){
            int mid = left + (right - left) / 2;
            mergeSort(list, left, mid);
            mergeSort(list, mid + 1, right);
            // 合并
            merge(list, left, mid, right);
        }
    }

    public static void merge(List<Student> list,int left,int mid,int right){
        // 创建临时数组
        List<Student> temp = new ArrayList<>(right-left+1);
        int i = left; // 左
        int j = mid + 1; // 右
        // 合并
        while(i <= mid && j <= right){
            // 1是否排在2前面，根据成绩和学号判断
            if(shouldComeFirst(list.get(i), list.get(j))){
                temp.add(list.get(i));
                i++;
            }
            else{
                temp.add(list.get(j));
                j++;
            }
        }
        // 复制剩余
        while(i<=mid){
            temp.add(list.get(i));
            i++;
        }
        while(j<=right){
            temp.add(list.get(j));
            j++;
        }
        // 复制temp回原数组
        for(int k = 0; k < temp.size(); k++){
            list.set(left+k,temp.get(k));
        }
    }
    // 按语文成绩排序
    private static boolean shouldComeFirst(Student s1, Student s2) {
        // 先比较语文成绩
        if (s1.getChinese() > s2.getChinese()) {
            return true;    // s1语文成绩更高，应该排前面
        } else if (s1.getChinese() < s2.getChinese()) {
            return false;   // s1语文成绩更低，应该排后面
        } else {
            // 语文成绩相同，比较学号（从小到大）
            return s1.getId() < s2.getId();  // 学号小的排前面
        }
    }

    /* 生成索引文件idx，使用二叉平衡树 */
    // 步骤：读取排序好的文件-构建平衡树-保存树结构
    public static long generateIndexFile(){
        long start_time = System.currentTimeMillis();
        String filename = "2354100-hw2.idx";
        try{
            // 直接获取已排序的索引列表
            List<ScoreIndex> indexList = buildIndex();
            // DataOutputStream可以写入数据类型
            try (FileOutputStream fos = new FileOutputStream(filename);
                 DataOutputStream dos = new DataOutputStream(fos)){
                // 直接构建平衡二叉树
                buildBalancedTree(indexList, dos, 0, indexList.size() - 1);
            }
        } catch(IOException e){
            System.err.println("索引文件生成错误: " + e.getMessage());
            return -1;
        }
        long end_time = System.currentTimeMillis();
        long time_cost = end_time - start_time;
        System.out.println("生成" + filename + "完成，耗时：" + time_cost + "ms");
        return time_cost;
    }

    // 读取已排序的dat2文件，为每个语文成绩建立索引
    private static List<ScoreIndex> buildIndex() throws IOException {
        List<ScoreIndex> indexList = new ArrayList<>();
        Set<Integer> seenScores = new HashSet<>(); // 用于跟踪已见过的成绩
        String dataFile = "2354100-hw2.dat2";

        try(FileInputStream fis = new FileInputStream(dataFile);
            BufferedInputStream bis = new BufferedInputStream(fis)) {
            long position = 0;
            byte[] buffer = new byte[20];
            // 返回-1表示读到文件末尾
            while(bis.read(buffer) != -1) {
                ByteBuffer bb = ByteBuffer.wrap(buffer);
                int id = bb.getInt();
                float chinese = bb.getFloat();
                float math = bb.getFloat();
                float english = bb.getFloat();
                float overall = bb.getFloat();

                int chineseInt = (int) chinese;

                // 如果是第一次出现该成绩，则记录
                if(!seenScores.contains(chineseInt)) {
                    indexList.add(new ScoreIndex(chineseInt, position));
                    seenScores.add(chineseInt);
                }
                position += buffer.length;
            }
        }
        // 改为升序排序
        indexList.sort((a, b) -> Integer.compare(a.score, b.score));
        return indexList;
    }

    // 索引节点内部类
    private static class ScoreIndex {
        int score;// 语文成绩整数值
        long filePosition; // 第一次出现在文件中的位置
        ScoreIndex(int score, long filePosition) {
            this.score = score;
            this.filePosition = filePosition;
        }
    }

    // 构建平衡二叉树并写入文件
    // 每次都把当前区间分成两半，中间作为根节点
    private static void buildBalancedTree(List<ScoreIndex> indexList, DataOutputStream dos, int start, int end) throws IOException {
        // 终止条件：如果已经没有数据了，写入空节点标记
        if(start>end){
            // 写入空节点
            dos.writeBoolean(false);// 标记这是个空位置
            return;
        }
        // 找到中间位置
        int mid = start + (end - start) / 2;
        ScoreIndex current = indexList.get(mid);
        // 写入节点标记
        dos.writeBoolean(true);
        // 写入成绩
        dos.writeInt(current.score);
        // 写入位置
        dos.writeLong(current.filePosition);
        // 递归左子树
        buildBalancedTree(indexList, dos, start, mid - 1);
        // 递归右子树
        buildBalancedTree(indexList, dos, mid + 1, end);
    }
}
