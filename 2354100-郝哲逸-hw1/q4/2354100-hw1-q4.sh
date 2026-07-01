#!/bin/bash
#输出重定向到日志
LOG_FILE="2354100-hw1-q4.log"
exec > $LOG_FILE

#参数个数验证
if [ $# -ne 2 ]
then
	echo "参数个数错误，方法：$0 <文件名称> <单词>"
	exit 1
fi

file="$1"
word="$2"

#检查文件存在
if [ ! -f "$file" ]
then
	echo "文件不存在"
	exit 1
fi

#使用grep匹配，-w完整匹配，-o考虑每行中的个数，输出多行匹配的word
#wc -l统计行数
ans=$(grep -w -o "$word" "$file" | wc -l)

#输出
echo "单词'$word'在文件'$file'中出现'$ans'次"
