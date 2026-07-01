#!/bin/bash

# 首先生成数据文件
if [ ! -f "2354100-hw2.dat1" ]; then
    java q1.GenerateFile
fi

# 启动单线程服务器
echo "启动单线程服务器..."
gnome-terminal --title="单线程服务器 - 端口8888" -- java q2.server1

# 等待服务器启动
sleep 3

# 启动客户端
echo "启动客户端..."
gnome-terminal --title="客户端" -- java q2.client

echo "- 服务器运行在: localhost:8888"
echo "- 客户端已打开，可以进行查询"