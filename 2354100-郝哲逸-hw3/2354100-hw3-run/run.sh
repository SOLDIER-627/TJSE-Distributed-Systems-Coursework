#!/bin/bash

# 设置目录路径
SRC_DIR="../2354100-hw3-src"
BIN_DIR="./bin"

# 清理之前的编译结果
rm -rf $BIN_DIR

# 创建输出目录
mkdir -p $BIN_DIR

# 编译所有Java文件
echo "编译中"
javac -cp "$SRC_DIR" -d $BIN_DIR $(find $SRC_DIR -name "*.java")

# 检查编译是否成功
if [ $? -ne 0 ]; then
    echo "编译失败！"
    exit 1
fi

# 运行 DistributedSystemClient
echo "运行 DistributedSystemClient..."
java -cp $BIN_DIR DistributedSystemClient
