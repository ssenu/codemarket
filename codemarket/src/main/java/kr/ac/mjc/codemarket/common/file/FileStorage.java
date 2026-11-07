package kr.ac.mjc.codemarket.common.file;

import java.io.InputStream;
import org.springframework.core.io.Resource;

/** 파일 저장소. 지금은 로컬 디스크이고, 나중에 S3 구현으로 바꿀 수 있다. */
public interface FileStorage {

    /** 내용을 저장하고 랜덤 키를 돌려준다. */
    String save(InputStream content);

    Resource open(String key);

    void delete(String key);
}
