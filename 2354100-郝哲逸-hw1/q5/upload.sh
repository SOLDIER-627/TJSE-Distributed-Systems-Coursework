#!/bin/bash
#配置信息
user="root"
host="121.43.43.136"
port="22"
path="/home/DS"

script="2354100-hw1-q5.sh"
log="2354100-hw1-q5.log"
seconds="60"

#上传,-P $port指定端口
scp -P $port $script $user@$host:$path/
#执行，ssh登录
ssh -p $port $user@$host "chmod +x $path/$script && $path/$script $seconds" > $log

echo "查看日志：$log"
