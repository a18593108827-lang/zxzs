package com.example.hs.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.hs.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
