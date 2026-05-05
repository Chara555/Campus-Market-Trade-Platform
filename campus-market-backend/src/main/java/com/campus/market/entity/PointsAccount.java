package com.campus.market.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("points_accounts")
public class PointsAccount {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long points;
}
