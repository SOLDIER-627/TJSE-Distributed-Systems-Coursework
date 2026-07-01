#!/bin/bash
#输出重定向到日志
LOG_FILE="2354100-hw1-q3.log"
exec > $LOG_FILE

#参数个数验证
if [ $# -ne 2 ]
then
	echo "参数个数错误，方法：$0 <目录> <文件名称>"
	exit 1
fi

dir="$1"
file="$2"

#检查目录存在
if [ ! -d "$dir" ]
then
	echo "目录不存在"
	exit 1
fi

#find命令寻找
ans=$(find "$dir" -type f -name "$file")

#检查并输出
if [ -n "$ans" ]
then
	echo "$ans"
else
	echo "文件不存在"
fi

