#!/bin/bash
#判断质数:1.大于2的偶数一定不是质数 2.大于2的奇数是否被（2-根号n）下整除
#判断质数函数
is_prime(){
	local num=$1
	#小于2
	if [ $num -lt 2 ]
	then 
		return 1
	fi
	#大于2
	for((i=2;i*i<=num;i++))
	do
		if [ $((num % i)) -eq 0 ]
		then
			return 1
		fi
	done
	return 0
}

#累加
sum=0
for((n=1;n<=100;n++))
do 
	if is_prime $n
	then
		sum=$((sum+n))
	fi
done
#输出
echo "1-100之间所有的质数之和：$sum" > 2354100-hw1-q1.log
		

