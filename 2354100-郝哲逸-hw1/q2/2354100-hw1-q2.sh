#!/bin/bash
#输出重定向到日志
LOG_FILE="2354100-hw1-q2.log"
exec > $LOG_FILE

#错误检查，$#输出参数个数
if [ $# -ne 1 ]
then
	echo "输入错误，方法：$0 <目录>"
	exit 1
fi

#双引号整体取（包括空格）
dir="$1"

#检查目录存在
if [ ! -d "$dir" ]
then
	echo "目录不存在"
	exit 1
fi

#遍历并输出
for file in "$dir"/*
do	
	#只考虑普通文件而不是目录
	if [ -f "$file" ]
	then
		#文件名去路径
		filename=$(basename "$file")
		#转小写，输出为字符串，然后管道到字符转换命令tr，最后赋值
		lower_filename=$(echo "$filename" | tr '[:upper:]' '[:lower:]')
		echo "$lower_filename"
	fi
done | sort #默认升序
	

