#!/bin/bash
echo "先输入1生成1-4问的所有文件，然后再输入2/3进行查询"
echo "1. 生成所有数据文件"
echo "2. 按学号查询"
echo "3. 按语文成绩范围查询"
echo "请选择功能 (1-3): "
read choice

case $choice in
    1)
        echo "开始生成数据文件..."
        java q1.GenerateFile
        ;;
    2)
        echo "按学号查询"
        java q1.QueryById
        ;;
    3)
        echo "按语文成绩范围查询"
        java q1.QueryByScore
        ;;
    *)
        echo "无效选择"
        ;;
esac
