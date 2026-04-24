package com.example.hs.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.hs.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {
}
