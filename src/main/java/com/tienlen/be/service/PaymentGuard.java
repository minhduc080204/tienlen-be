package com.tienlen.be.service;

import com.tienlen.be.entity.UsedTxHash;
import com.tienlen.be.exception.BadRequestException;
import com.tienlen.be.exception.ConflictException;
import com.tienlen.be.repository.TransactionRepository;
import com.tienlen.be.repository.UsedTxHashRepository;
import com.tienlen.be.repository.UserAvatarRepository;
import com.tienlen.be.repository.UserNftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/** Checks shared by every endpoint that grants something for a blockchain payment. */
@Service
@RequiredArgsConstructor
public class PaymentGuard {

    private static final Pattern ADDRESS = Pattern.compile("0x[0-9a-fA-F]{40}");
    private static final Pattern TX_HASH = Pattern.compile("0x[0-9a-fA-F]{64}");
    private static final Pattern SIGNATURE = Pattern.compile("0x[0-9a-fA-F]{130}");

    private final UsedTxHashRepository usedTxHashRepository;
    private final TransactionRepository transactionRepository;
    private final UserNftRepository userNftRepository;
    private final UserAvatarRepository userAvatarRepository;

    /** The text the user signs in their wallet. The frontend must build exactly this. */
    public static String ownershipMessage(Long userId, String walletAddress) {
        return "Tien Len wallet verification\nAccount ID: " + userId
                + "\nWallet: " + walletAddress.toLowerCase(Locale.ROOT);
    }

    /**
     * Proves that the signed-in account controls the paying wallet, so nobody can
     * redeem a payment they merely saw on the public chain.
     */
    public void requireWalletOwnership(Long userId, String walletAddress, String signature) {
        if (walletAddress == null || !ADDRESS.matcher(walletAddress).matches()) {
            throw new BadRequestException("Địa chỉ ví không hợp lệ");
        }
        if (signature == null || !SIGNATURE.matcher(signature).matches()) {
            throw new BadRequestException("Thiếu chữ ký xác nhận ví");
        }
        String signer;
        try {
            byte[] bytes = Numeric.hexStringToByteArray(signature);
            byte v = bytes[64];
            if (v < 27) {
                v += 27;
            }
            Sign.SignatureData data = new Sign.SignatureData(
                    v, Arrays.copyOfRange(bytes, 0, 32), Arrays.copyOfRange(bytes, 32, 64));
            BigInteger publicKey = Sign.signedPrefixedMessageToKey(
                    ownershipMessage(userId, walletAddress).getBytes(StandardCharsets.UTF_8), data);
            signer = "0x" + Keys.getAddress(publicKey);
        } catch (Exception e) {
            throw new BadRequestException("Chữ ký ví không hợp lệ");
        }
        if (!signer.equalsIgnoreCase(walletAddress)) {
            throw new BadRequestException("Chữ ký không thuộc về ví đã nhập");
        }
    }

    /**
     * Marks a transaction as redeemed. Call inside the transaction that grants the
     * item, after all other checks: if granting fails, the claim rolls back with it.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void claimTransaction(String txHash, Long userId) {
        if (txHash == null || !TX_HASH.matcher(txHash).matches()) {
            throw new BadRequestException("Mã giao dịch không hợp lệ");
        }
        String hash = txHash.toLowerCase(Locale.ROOT);
        // The last three tables cover payments redeemed before used_tx_hashes existed
        if (usedTxHashRepository.existsById(hash)
                || transactionRepository.existsByTxHash(hash)
                || userNftRepository.existsByTxHash(hash)
                || userAvatarRepository.existsByTxHash(hash)) {
            throw alreadyUsed();
        }
        try {
            usedTxHashRepository.saveAndFlush(new UsedTxHash(hash, userId));
        } catch (DataIntegrityViolationException e) {
            throw alreadyUsed();
        }
    }

    private static ConflictException alreadyUsed() {
        return new ConflictException("Giao dịch blockchain này đã được sử dụng");
    }
}
