package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Component;

/**
 * 계약은 당사자(의뢰인과 제작자)만 본다. 관리자도 아니다. 남의 계약은 있는지조차 알리지 않는다(404, 스펙 8.3, 12장 "남의 계약 404").
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class ContractAccess {

    private final ContractRepository contracts;

    public ContractAccess(ContractRepository contracts) {
        this.contracts = contracts;
    }

    public Contract viewable(long contractId, long viewerId) {
        return contracts.findById(contractId).filter(contract -> contract.isParty(viewerId)).orElseThrow(ContractAccess::notFound);
    }

    /** viewable과 같지만 행을 잠근다. 계약을 바꾸는 쪽이 READ COMMITTED 트랜잭션의 첫 조회로 쓴다. */
    public Contract locked(long contractId, long viewerId) {
        return contracts.findWithLockById(contractId).filter(contract -> contract.isParty(viewerId)).orElseThrow(ContractAccess::notFound);
    }

    public static User self(Contract contract, long userId) {
        return contract.getClient().getId() == userId ? contract.getClient() : contract.getSeller();
    }

    public static User counterpart(Contract contract, long userId) {
        return contract.getClient().getId() == userId ? contract.getSeller() : contract.getClient();
    }

    static BusinessException notFound() {
        return BusinessException.notFound("계약을 찾을 수 없습니다.");
    }
}
