#!/bin/bash

#验证参数个数
if [ $# -ne 1 ]
then
	echo "参数个数错误，方法：$0 <秒数>"
	exit 1
fi

seconds="$1"

#错误检查，秒数是正整数
if ! (( seconds > 0 ))
then
	echo "参数应该为正整数"
	exit 1
fi

echo "倒计时开始"
for((i=0;i<=$seconds;i++))
do
	sleep 1
	remain_time=$((seconds - i))
	if [ $((i%10)) -eq 0 ]
	then
		echo "剩余$remain_time秒"
	fi
done
echo "倒计时结束"
