# 分布式系统编程作业2 - 网络IO编程

## 项目结构

```
.
├── q1/
│   ├── 2354100-hw2-q1-src/     # 第一题源代码
│   └── 2354100-hw2-q1-run/     # 第一题运行脚本
└── q2/
    ├── 2354100-hw2-q2-src/     # 第二题源代码
    └── 2354100-hw2-q2-run/     # 第二题运行脚本
```

## 文件说明

### 第一题(Q1) - 数据文件生成与查询

- [Student.java](q1/2354100-hw2-q1-src/Student.java) - 学生信息类，包含学号和各科成绩
- [GenerateFile.java](q1/2354100-hw2-q1-src/GenerateFile.java) - 生成各类数据文件，包括txt、dat1、dat2和idx文件
- [QueryById.java](q1/2354100-hw2-q1-src/QueryById.java) - 根据学号查询学生信息
- [QueryByScore.java](q1/2354100-hw2-q1-src/QueryByScore.java) - 根据语文成绩范围查询学生信息

### 第二题(Q2) - 网络IO编程

- [Rclass.java](q2/2354100-hw2-q2-src/Rclass.java) - 包含查询请求和响应类，以及查询处理器
- [client.java](q2/2354100-hw2-q2-src/client.java) - 客户端程序，提供用户界面发送查询请求
- [server1.java](q2/2354100-hw2-q2-src/server1.java) - 单线程服务器，依次处理客户端请求
- [server2.java](q2/2354100-hw2-q2-src/server2.java) - 多线程服务器，可并发处理多个客户端请求

## 运行说明

### 第一题(Q1) - 数据文件生成与查询

1. 生成数据文件和查询:
   ```bash
   cd q1/2354100-hw2-q1-run
   ./run_q1.sh
   ```

### 第二题(Q2) - 网络IO编程

**重要注意事项:**
1. Q2使用了Q1的类，如果需要重新编译，请重新编译所有文件
2. Q2需要安装`gnome-terminal`来运行脚本以生成终端
3. 如果终端出现乱码，需安装:
   ```bash
   sudo apt install fonts-noto-cjk fonts-wqy-microhei
   ```

运行单线程服务器版本:
```bash
cd q2/2354100-hw2-q2-run
./run_q2_single.sh
```

运行多线程服务器版本:
```bash
cd q2/2354100-hw2-q2-run
./run_q2_multi.sh
```
