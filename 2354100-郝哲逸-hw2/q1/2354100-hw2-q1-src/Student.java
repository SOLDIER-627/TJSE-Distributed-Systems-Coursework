package q1;

import java.io.Serializable;

// 创建学生类
public class Student implements Serializable {
    private int id;
    private float chinese;
    private float math;
    private float english;
    private float overall;
    // 构造函数
    public Student(int id, float chinese, float math, float english, float overall) {
        this.id = id;
        this.chinese = chinese;
        this.math = math;
        this.english = english;
        this.overall = overall;
    }

    // getter
    public int getId() { return id;}
    public float getChinese() { return chinese;}
    public float getMath() { return math;}
    public float getEnglish() { return english;}
    public float getOverall() { return overall;}

    public String toString(){
        return String.format("%d,%.1f,%.1f,%.1f,%.1f",id, chinese, math, english, overall);
    }
    public String grade(){
        return String.format("%.1f,%.1f,%.1f,%.1f",chinese, math, english, overall);
    }
}
