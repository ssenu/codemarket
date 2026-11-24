package kr.ac.mjc.codemarket.seller.repository;

/** 월별 합계 한 줄. GROUP BY year, month 쿼리의 결과다. */
public interface MonthTotal {

    Integer getYr();

    Integer getMon();

    Number getTotal();
}
