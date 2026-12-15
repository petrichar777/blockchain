package com.blockchain.demo.service;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint64;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameter;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthBlock;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.core.methods.response.EthGetTransactionReceipt;
import org.web3j.protocol.core.methods.response.EthSendTransaction;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.protocol.http.HttpService;
import org.web3j.utils.Numeric;

import com.blockchain.demo.config.ChainProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.OkHttpClient;
import jakarta.annotation.PreDestroy;

@Service
public class ChainService {

    private static final Logger log = LoggerFactory.getLogger(ChainService.class);

    private static final List<TypeReference<?>> GET_WORK_OUTPUTS = List.of(
            TypeReference.create(Bytes32.class),
            TypeReference.create(Bytes32.class),
            TypeReference.create(Address.class),
            TypeReference.create(Uint64.class),
            TypeReference.create(Bool.class));

    private final ChainProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private volatile Web3j web3j;
    private volatile String cachedContractAddress;

    public ChainService(ChainProperties properties) {
        this.properties = properties;
    }

    public ChainStatus status() {
        try {
            long blockNumber = client().ethBlockNumber().send().getBlockNumber().longValue();
            String address = null;
            try {
                address = contractAddress();
            } catch (Exception e) {
                log.debug("合约地址尚未就绪: {}", e.getMessage());
            }
            return new ChainStatus(true, address, blockNumber, properties.getRpcUrl(), null);
        } catch (Exception e) {
            return new ChainStatus(false, null, -1L, properties.getRpcUrl(), rootMessage(e));
        }
    }

    public ChainReceipt register(String assetId, String fileHash, String metaHash) {
        try {
            Web3j client = client();
            String contract = contractAddress();
            Function function = new Function("register",
                    List.of(bytes32(assetId), bytes32(fileHash), bytes32(metaHash)),
                    List.of());
            String data = FunctionEncoder.encode(function);

            BigInteger nonce = client
                    .ethGetTransactionCount(properties.getFromAddress(), DefaultBlockParameterName.PENDING)
                    .send().getTransactionCount();
            BigInteger gasPrice = client.ethGasPrice().send().getGasPrice();

            Transaction transaction = Transaction.createFunctionCallTransaction(
                    properties.getFromAddress(),
                    nonce,
                    gasPrice,
                    BigInteger.valueOf(properties.getGasLimit()),
                    contract,
                    data);

            EthSendTransaction response = client.ethSendTransaction(transaction).send();
            if (response.hasError()) {
                throw new ChainException("上链失败：" + response.getError().getMessage());
            }
            String txHash = response.getTransactionHash();
            TransactionReceipt receipt = waitForReceipt(client, txHash);
            Long blockNumber = receipt != null && receipt.getBlockNumber() != null
                    ? receipt.getBlockNumber().longValue()
                    : null;
            LocalDateTime chainTime = blockNumber != null ? blockTime(client, blockNumber) : LocalDateTime.now();
            log.info("作品上链成功 assetId={} tx={} block={}", assetId, txHash, blockNumber);
            return new ChainReceipt(txHash, blockNumber, chainTime);
        } catch (ChainException e) {
            throw e;
        } catch (Exception e) {
            throw new ChainException("链上登记失败：" + rootMessage(e), e);
        }
    }

    public ChainWork getWork(String assetId) {
        Function function = new Function("getWork",
                List.of(bytes32(assetId)),
                GET_WORK_OUTPUTS);
        List<Type> result = call(function);
        if (result.size() < 5) {
            throw new ChainException("链上返回值格式异常");
        }
        String fileHash = toHex((byte[]) result.get(0).getValue());
        String metaHash = toHex((byte[]) result.get(1).getValue());
        String owner = String.valueOf(result.get(2).getValue());
        long registeredAt = ((BigInteger) result.get(3).getValue()).longValue();
        boolean exists = (Boolean) result.get(4).getValue();
        return new ChainWork(fileHash, metaHash, owner, registeredAt, exists);
    }

    public boolean exists(String assetId) {
        Function function = new Function("exists",
                List.of(bytes32(assetId)),
                List.of(TypeReference.create(Bool.class)));
        List<Type> result = call(function);
        return !result.isEmpty() && (Boolean) result.get(0).getValue();
    }

    public boolean verify(String assetId, String fileHash) {
        Function function = new Function("verify",
                List.of(bytes32(assetId), bytes32(fileHash)),
                List.of(TypeReference.create(Bool.class)));
        List<Type> result = call(function);
        return !result.isEmpty() && (Boolean) result.get(0).getValue();
    }

    private List<Type> call(Function function) {
        try {
            String data = FunctionEncoder.encode(function);
            EthCall response = client().ethCall(
                    Transaction.createEthCallTransaction(
                            properties.getFromAddress(), contractAddress(), data),
                    DefaultBlockParameterName.LATEST).send();
            if (response.hasError()) {
                throw new ChainException("链上查询失败：" + response.getError().getMessage());
            }
            return FunctionReturnDecoder.decode(response.getValue(), function.getOutputParameters());
        } catch (ChainException e) {
            throw e;
        } catch (Exception e) {
            throw new ChainException("链上查询失败：" + rootMessage(e), e);
        }
    }

    private TransactionReceipt waitForReceipt(Web3j client, String txHash) throws IOException, InterruptedException {
        for (int i = 0; i < 30; i++) {
            EthGetTransactionReceipt response = client.ethGetTransactionReceipt(txHash).send();
            Optional<TransactionReceipt> receipt = response.getTransactionReceipt();
            if (receipt.isPresent()) {
                return receipt.get();
            }
            Thread.sleep(100L);
        }
        return null;
    }

    private LocalDateTime blockTime(Web3j client, long blockNumber) {
        try {
            EthBlock block = client
                    .ethGetBlockByNumber(DefaultBlockParameter.valueOf(BigInteger.valueOf(blockNumber)), false)
                    .send();
            long timestamp = block.getBlock().getTimestamp().longValue();
            return LocalDateTime.ofInstant(Instant.ofEpochSecond(timestamp), ZoneId.systemDefault());
        } catch (Exception e) {
            return LocalDateTime.now();
        }
    }

    private String contractAddress() {
        if (properties.getContractAddress() != null && !properties.getContractAddress().isBlank()) {
            return properties.getContractAddress().trim();
        }
        if (cachedContractAddress != null) {
            return cachedContractAddress;
        }
        synchronized (this) {
            if (cachedContractAddress != null) {
                return cachedContractAddress;
            }
            Path deployedFile = Paths.get(properties.getDeployedFile()).toAbsolutePath().normalize();
            if (!Files.exists(deployedFile)) {
                throw new ChainException("未找到合约部署信息，请先在 code/chain 执行 npm run deploy（期望文件："
                        + deployedFile + "）");
            }
            try {
                JsonNode root = objectMapper.readTree(deployedFile.toFile());
                String address = root.path("address").asText("");
                if (address.isBlank()) {
                    throw new ChainException("合约部署文件中缺少 address 字段：" + deployedFile);
                }
                cachedContractAddress = address;
                return address;
            } catch (ChainException e) {
                throw e;
            } catch (Exception e) {
                throw new ChainException("读取合约部署文件失败：" + rootMessage(e), e);
            }
        }
    }

    private Web3j client() {
        if (web3j == null) {
            synchronized (this) {
                if (web3j == null) {
                    OkHttpClient httpClient = new OkHttpClient.Builder()
                            .connectTimeout(Duration.ofSeconds(3))
                            .readTimeout(Duration.ofSeconds(15))
                            .build();
                    web3j = Web3j.build(new HttpService(properties.getRpcUrl(), httpClient, false));
                }
            }
        }
        return web3j;
    }

    private static Bytes32 bytes32(String hex) {
        byte[] bytes = Numeric.hexStringToByteArray(hex);
        if (bytes.length != 32) {
            throw new IllegalArgumentException("哈希必须是 32 字节长度：" + hex);
        }
        return new Bytes32(bytes);
    }

    private static String toHex(byte[] bytes) {
        return "0x" + Numeric.toHexStringNoPrefix(bytes);
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }

    @PreDestroy
    public void shutdown() {
        Web3j client = web3j;
        if (client != null) {
            try {
                client.shutdown();
            } catch (Exception ignored) {
                // 关闭失败不影响进程退出
            }
        }
    }

    public record ChainStatus(boolean connected, String contractAddress, long blockNumber, String rpcUrl, String error) {
    }

    public record ChainReceipt(String txHash, Long blockNumber, LocalDateTime chainTime) {
    }

    public record ChainWork(String fileHash, String metaHash, String owner, long registeredAt, boolean exists) {
    }
}
