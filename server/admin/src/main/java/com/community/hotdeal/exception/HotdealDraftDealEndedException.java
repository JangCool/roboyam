package com.community.hotdeal.exception;

import com.community.zconfiguration.exception.CommonException;
import com.community.zconfiguration.message.MessageRef;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** 게시한 글의 딜이 종료됐다 — 딜 칸을 고칠 수 없다(409 — 회원 고치기의 {@code DEAL_ENDED} 와 같은 코드·문구, 기간 종료는 고칠 수 있다) */
public class HotdealDraftDealEndedException extends CommonException {

    public HotdealDraftDealEndedException() {
        super(HttpStatus.CONFLICT, "DEAL_ENDED", new MessageRef("error.DEAL_ENDED"), Map.of(), null);
    }
}
