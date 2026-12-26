package com.tienlen.be.service;

import com.tienlen.be.exception.BadRequestException;
import com.tienlen.be.exception.ConflictException;
import com.tienlen.be.repository.TransactionRepository;
import com.tienlen.be.repository.UsedTxHashRepository;
import com.tienlen.be.repository.UserAvatarRepository;
import com.tienlen.be.repository.UserNftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.web3j.crypto.Credentials;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentGuardTest {

    // Throwaway keys, used only in this test
    private static final Credentials PAYER = Credentials.create("1".repeat(64));
    private static final Credentials OTHER = Credentials.create("2".repeat(64));
    private static final String TX = "0x" + "Ab".repeat(32);

    private final UsedTxHashRepository used = mock(UsedTxHashRepository.class);
    private final TransactionRepository transactions = mock(TransactionRepository.class);
    private final UserNftRepository nfts = mock(UserNftRepository.class);
    private final UserAvatarRepository avatars = mock(UserAvatarRepository.class);
    private PaymentGuard guard;

    @BeforeEach
    void setUp() {
        guard = new PaymentGuard(used, transactions, nfts, avatars);
    }

    private static String sign(Credentials signer, Long userId, String wallet) {
        Sign.SignatureData s = Sign.signPrefixedMessage(
                PaymentGuard.ownershipMessage(userId, wallet).getBytes(StandardCharsets.UTF_8), signer.getEcKeyPair());
        return Numeric.toHexString(s.getR()) + Numeric.toHexStringNoPrefix(s.getS()) + Numeric.toHexStringNoPrefix(s.getV());
    }

    @Test
    void acceptsSignatureOfPayingWallet() {
        String wallet = PAYER.getAddress();
        assertDoesNotThrow(() -> guard.requireWalletOwnership(7L, wallet, sign(PAYER, 7L, wallet)));
    }

    @Test
    void rejectsSignatureMadeForAnotherAccount() {
        String wallet = PAYER.getAddress();
        assertThrows(BadRequestException.class,
                () -> guard.requireWalletOwnership(8L, wallet, sign(PAYER, 7L, wallet)));
    }

    @Test
    void rejectsSignatureOfAnotherWallet() {
        String wallet = PAYER.getAddress();
        assertThrows(BadRequestException.class,
                () -> guard.requireWalletOwnership(7L, wallet, sign(OTHER, 7L, wallet)));
    }

    @Test
    void rejectsMissingOrMalformedInput() {
        String wallet = PAYER.getAddress();
        assertThrows(BadRequestException.class, () -> guard.requireWalletOwnership(7L, wallet, null));
        assertThrows(BadRequestException.class, () -> guard.requireWalletOwnership(7L, null, sign(PAYER, 7L, wallet)));
        assertThrows(BadRequestException.class,
                () -> guard.requireWalletOwnership(7L, wallet, "0x" + "0".repeat(130)));
        assertThrows(BadRequestException.class, () -> guard.claimTransaction("0x123", 7L));
    }

    @Test
    void claimsAnUnusedTransactionOnceInLowerCase() {
        guard.claimTransaction(TX, 7L);
        verify(used).saveAndFlush(argThat(u -> u.getId().equals(TX.toLowerCase())));
    }

    @Test
    void rejectsTransactionAlreadyUsedForAnyPurchaseType() {
        when(transactions.existsByTxHash(TX.toLowerCase())).thenReturn(true);
        assertThrows(ConflictException.class, () -> guard.claimTransaction(TX, 7L));
        verify(used, never()).saveAndFlush(any());
    }

    @Test
    void turnsConcurrentClaimIntoConflict() {
        when(used.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThrows(ConflictException.class, () -> guard.claimTransaction(TX, 7L));
    }
}
