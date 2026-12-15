const { expect } = require("chai");

describe("WorkRegistry", function () {
  let registry;
  let owner;

  const assetId = ethers.id("asset:作品一");
  const fileHash = ethers.id("sha256:image1");
  const metaHash = ethers.id("meta:作品一");

  beforeEach(async function () {
    [owner] = await ethers.getSigners();
    const factory = await ethers.getContractFactory("WorkRegistry");
    registry = await factory.deploy();
    await registry.waitForDeployment();
  });

  it("登记后可以查询到指纹与登记人", async function () {
    await registry.register(assetId, fileHash, metaHash);

    const record = await registry.getWork(assetId);
    expect(record.fileHash).to.equal(fileHash);
    expect(record.metaHash).to.equal(metaHash);
    expect(record.owner).to.equal(owner.address);
    expect(record.exists).to.equal(true);
    expect(record.registeredAt).to.be.greaterThan(0);
  });

  it("verify 仅当指纹一致时返回 true", async function () {
    await registry.register(assetId, fileHash, metaHash);
    expect(await registry.verify(assetId, fileHash)).to.equal(true);
    expect(await registry.verify(assetId, ethers.id("other"))).to.equal(false);
  });

  it("同一资产重复登记会被拒绝", async function () {
    await registry.register(assetId, fileHash, metaHash);
    await expect(
      registry.register(assetId, fileHash, metaHash)
    ).to.be.revertedWith("ALREADY_REGISTERED");
  });

  it("空指纹不允许登记", async function () {
    await expect(
      registry.register(ethers.ZeroHash, fileHash, metaHash)
    ).to.be.revertedWith("EMPTY_ASSET_ID");
    await expect(
      registry.register(assetId, ethers.ZeroHash, metaHash)
    ).to.be.revertedWith("EMPTY_FILE_HASH");
  });
});
