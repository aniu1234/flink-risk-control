package com.qinyadan.risk.control.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.qinyadan.risk.control.entity.Rule;
import com.qinyadan.risk.control.mapper.RuleMapper;
import org.springframework.stereotype.Service;

@Service
public class RuleService extends ServiceImpl<RuleMapper, Rule> implements IService<Rule> {
}
