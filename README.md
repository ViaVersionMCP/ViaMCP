
# ViaMCP
ViaVersion VersionSwitcher for Minecraft Coder Pack (MCP)

## About
If you are interested in the project, or you have issues / suggestions, feel free to join our discord!
[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/V6xUFnmRpJ)

## Content
<!-- TOC -->
* [ViaMCP](#viamcp)
  * [Setup](#setup)
    * [Main-Class](#main-class)
    * [NetworkManager](#networkmanager)
  * [Version Control](#version-control)
    * [Version Slider](#version-slider)
  * [Clientside Fixes](#clientside-fixes)
    * [Attack Order Fixes](#attack-order-fixes)
    * [Block Sound Fixes](#block-sound-fixes)
    * [Transaction Fixes for 1.17+](#transaction-fixes-for-117)
    * [SequenceId Fixes for 1.19+](#sequenceid-fix-for-119)
    * [~~Client Tick Fixes for 1.21.2+~~](#client-tick-fixes-for-1212)
    * [New Attributes Fixes for 26.2+](#new-attributes-fix-for-262)
    * [Hypixel Join Fix](#hypixel-join-fix)
    * [Login Fixes for 26.4+](#login-fixes-for-264)
  * [Sending raw packets (e.g 1.9 interactions)](#sending-raw-packets-eg-19-interactions)
  * [Exporting Without JAR Files](#exporting-without-jar-files)
<!-- TOC -->
# Updating notice for the latest version (if you are on ViaVersion 5.9.x or above)
ViaVersion 5.9.0 did some changes to the packet registrations and Protocol API, you need to make sure your codes are being loaded after Via* platforms initiated.

For example

Like you do as [this](#main-class) do, after that you need delay the registration or replacement you have implemented.
```java
try {
    ViaMCP.create();
    
    // In case you want a version slider like in the Minecraft options, you can use this code here, please choose one of those:
          
    ViaMCP.INSTANCE.initAsyncSlider(); // For top left aligned slider
    ViaMCP.INSTANCE.initAsyncSlider(x, y, width (min. 110), height (recommended 20)); // For custom position and size slider

    // here
    new Thread(() -> {
        try {
            Thread.sleep(1000); // Just make sure the viaversions are fully loaded, adjust it depend on your device.
        } catch (Throwable ignored) {}

        ViaMCP.INSTANCE.applyFix(); // Check the bugs you want to fix.
    }).start();
} catch (Exception e) {
    e.printStackTrace();
}
```

Moreover, you have to update your registration code if you ever overrided packets which are *already registered* in Via* libraries:
```java
// Old
final Protocol1_17To1_16_4 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_17To1_16_4.class);
protocol.registerClientbound(ClientboundPackets1_17.PING, ClientboundPackets1_16_2.CONTAINER_ACK, wrapper -> {}, true);
protocol.registerServerbound(ServerboundPackets1_16_2.CONTAINER_ACK, ServerboundPackets1_17.PONG, wrapper -> {}, true);

// New
final Protocol1_17To1_16_4 protocol = Via.getManager().getProtocolManager().getProtocol(Protocol1_17To1_16_4.class);
protocol.replaceClientbound(ClientboundPackets1_17.PING, wrapper -> {});
protocol.replaceServerbound(ServerboundPackets1_16_2.CONTAINER_ACK, wrapper -> {});
```
Otherwise, your registration code may be forcely overrided by ViaVersion itself or result in a failure (not working or crash).

# Updating notice for existing users (if you are new to ViaMCP, you can ignore this)
ViaVersion 4.10.0 did some changes to the ProtocolVersion API, you have to update your own code if you ever used the ViaLoadingBase class:
```java
// Old
ViaLoadingBase.getInstance().getTargetVersion().isOlderThan(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().isNewerThan(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().isNewerThanOrEqualTo(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().isOlderThanOrEqualTo(ProtocolVersion.v1_8);

ViaLoadingBase.getInstance().getTargetVersion().getIndex();

// New
ViaLoadingBase.getInstance().getTargetVersion().olderThan(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().newerThan(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_8);
ViaLoadingBase.getInstance().getTargetVersion().olderThanOrEqualTo(ProtocolVersion.v1_8);

ViaLoadingBase.PROTOCOLS.indexOf(ViaLoadingBase.getInstance().getTargetVersion());
```
In addition to that, the *ComparableProtocolVersion* class has been removed and it's methods have been moved to the *ProtocolVersion* class.

## Setup
Firstly, you will need to add the listed libraries into your dependencies in IntelliJ or Eclipse

Dependencies (Included inside ``libraries`` folder)
```
ViaVersion-[ver]-downgraded.jar > ViaVersion > https://github.com/ViaVersion/ViaVersion
ViaBackwards-[ver]-downgraded.jar > ViaBackwards > https://github.com/ViaVersion/ViaBackwards
ViaRewind-[ver]-downgraded.jar > ViaRewind > https://github.com/ViaVersion/ViaRewind
```

Secondly, you need to add code that allows you to actually use ViaMCP (**Choose the version folder that corresponds with your client version**)

For other versions than 1.8.x and 1.12.2, you will need to modify the code to fit your client version. You can see namings for
other major versions [here](https://github.com/ViaVersion/ViaForge)

NOTE:
ViaVersion 5.0.0+ doesn't support Java 8 anymore, therefore when updating the libraries yourself, you need to download
the -Java8 jar files from the [ci server](https://ci.viaversion.com/) or generate them yourself using [this](https://github.com/ViaVersion/ViaForge/tree/legacy-1.8?tab=readme-ov-file#installation) tool.
*If you find the java source files lacking imports, fix it yourself.*

### Main-Class
Add this to the main class of your client (aka injection function)

```java
try {
    ViaMCP.create();
    
    // In case you want a version slider like in the Minecraft options, you can use this code here, please choose one of those:
          
    ViaMCP.INSTANCE.initAsyncSlider(); // For top left aligned slider
    ViaMCP.INSTANCE.initAsyncSlider(x, y, width (min. 110), height (recommended 20)); // For custom position and size slider
} catch (Exception e) {
    e.printStackTrace();
}
```

### NetworkManager
You will need to modify 2 methods inside NetworkManager.java

**1. Hook ViaVersion into the Netty Pipeline**

Find the method, that is ``func_181124_a``, ``createNetworkManagerAndConnect`` or contains ``(Bootstrap)((Bootstrap)((Bootstrap)(new Bootstrap()).group((EventLoopGroup)lazyloadbase.getValue())``

Find the vanilla network pipeline call:
```java
// 1.8.x client
p_initChannel_1_.pipeline().addLast((String)"timeout", (ChannelHandler)(new ReadTimeoutHandler(30))).addLast((String)"splitter", (ChannelHandler)(new MessageDeserializer2())).addLast((String)"decoder", (ChannelHandler)(new MessageDeserializer(EnumPacketDirection.CLIENTBOUND))).addLast((String)"prepender", (ChannelHandler)(new MessageSerializer2())).addLast((String)"encoder", (ChannelHandler)(new MessageSerializer(EnumPacketDirection.SERVERBOUND))).addLast((String)"packet_handler", (ChannelHandler)networkmanager);

// 1.12.x client
p_initChannel_1_.pipeline().addLast("timeout", new ReadTimeoutHandler(30)).addLast("splitter", new NettyVarint21FrameDecoder()).addLast("decoder", new NettyPacketDecoder(EnumPacketDirection.CLIENTBOUND)).addLast("prepender", new NettyVarint21FrameEncoder()).addLast("encoder", new NettyPacketEncoder(EnumPacketDirection.SERVERBOUND)).addLast("packet_handler", networkmanager);
```

After the vanilla network pipeline call, add the ViaMCP protocol pipeline hook:
```java
if (p_initChannel_1_ instanceof SocketChannel && ViaLoadingBase.getInstance().getTargetVersion().getVersion() != ViaMCP.NATIVE_VERSION) {
    final UserConnection user = new UserConnectionImpl(p_initChannel_1_, true);
    new ProtocolPipelineImpl(user);
    
    p_initChannel_1_.pipeline().addLast(new MCPVLBPipeline(user));
}
```

Your code should look like this afterwards (1.8.x for example), the vanilla network pipeline call should not be commented out and the ViaMCP protocol pipeline hook should be after the vanilla network pipeline call:
```java
p_initChannel_1_.pipeline().addLast((String)"timeout", (ChannelHandler)(new ReadTimeoutHandler(30))).addLast((String)"splitter", (ChannelHandler)(new MessageDeserializer2())).addLast((String)"decoder", (ChannelHandler)(new MessageDeserializer(EnumPacketDirection.CLIENTBOUND))).addLast((String)"prepender", (ChannelHandler)(new MessageSerializer2())).addLast((String)"encoder", (ChannelHandler)(new MessageSerializer(EnumPacketDirection.SERVERBOUND))).addLast((String)"packet_handler", (ChannelHandler)networkmanager);

if (p_initChannel_1_ instanceof SocketChannel && ViaLoadingBase.getInstance().getTargetVersion().getVersion() != ViaMCP.NATIVE_VERSION) {
    final UserConnection user = new UserConnectionImpl(p_initChannel_1_, true);
    new ProtocolPipelineImpl(user);
    
    p_initChannel_1_.pipeline().addLast(new MCPVLBPipeline(user));
}
```
###### Side note: If you want to send custom packets, you have to store the UserConnection instance in a variable for later, it's important that this variable is NOT STATIC since it's also used for pinging servers!

**2. Fix the compression in the NetworkManager#setCompressionTreshold function**

Simply call the following code at the end of the method in Minecraft:
```java
this.channel.pipeline().fireUserEventTriggered(new CompressionReorderEvent());
```

## Version Control
You will need to add a button to access the protocol switcher (or alternatively use the version slider under this section) <br>
In ``addSingleplayerMultiplayerButtons()`` function add (if in GuiMainMenu):
```java
this.buttonList.add(new GuiButton(69, 5, 5, 90, 20, "Version"));
```
In ``actionPerformed()`` function add:
```java
if (button.id == 69)
{
    this.mc.displayGuiScreen(new GuiProtocolSelector(this));
}
```
### Version Slider
You can also use a version slider to control ViaMCP versions
```java
this.buttonList.add(ViaMCP.INSTANCE.getAsyncVersionSlider());
```

## Clientside Fixes
### Attack Order Fixes
**Class: Minecraft.java** <br>
**Function: clickMouse()** <br>

**1.8.x** <br>
Replace ``this.thePlayer.swingItem();`` on the 1st line in the if-clause with:
```java
AttackOrder.sendConditionalSwing(this.objectMouseOver);
```
Replace ``this.playerController.attackEntity(this.thePlayer, this.objectMouseOver.entityHit);`` in the switch in case ``ENTITY`` with:
```java
AttackOrder.sendFixedAttack(this.thePlayer, this.objectMouseOver.entityHit);

```
**Class: EntityPlayerSP.java** <br>
**Function: swingItem()** <br>
Replace ``this.sendQueue.addToSendQueue(new C0APacketAnimation());`` with:
```java
if (ViaLoadingBase.getInstance().getTargetVersion().olderThanOrEqualTo(ProtocolVersion.v1_8)) {
    this.sendQueue.addToSendQueue(new C0APacketAnimation());
} else {
    AttackOrder.send1_9Animation();
}
```

**1.12.2** <br>
Replace ``this.player.swingArm(EnumHand.MAIN_HAND);`` at the last line in the else if-clause with:
```java
AttackOrder.sendConditionalSwing(this.objectMouseOver, EnumHand.MAIN_HAND);
```
Replace ``this.playerController.attackEntity(this.player, this.objectMouseOver.entityHit);`` in the switch in case ``ENTITY`` with:
```java
AttackOrder.sendFixedAttack(this.thePlayer, this.objectMouseOver.entityHit, EnumHand.MAIN_HAND);
```

### Block Sound Fixes
**Block Placement**

Replace all code in ``onItemUse`` function in the ``ItemBlock`` class with:
```java
return FixedSoundEngine.onItemUse(this, stack, playerIn, worldIn, pos, side, hitX, hitY, hitZ);
```

**Block Breaking**

Replace all code in ``destroyBlock`` function in the ``World`` class with:
```java
return FixedSoundEngine.destroyBlock(this, pos, dropBlock);
```

### Transaction Fixes for 1.17+
Call the ``fixTransactions();`` in the ``ViaMCP`` class file so ViaVersion doesn't remap anything in transaction packets.
After that, you need to do some changes in the Game code:

**Class: S32PacketConfirmTransaction.java** <br>
**Function: readPacketData()** <br>

Replace the code with this method:
```java
public void readPacketData(PacketBuffer buf) throws IOException {
    if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_17)) {
        this.windowId = buf.readInt();
    } else {
        this.windowId = buf.readUnsignedByte();
        this.actionNumber = buf.readShort();
        this.accepted = buf.readBoolean();
    }
}
```

**Class: C0FPacketConfirmTransaction.java** <br>
**Function: writePacketData()** <br>

Replace the code with this method:
```java
public void writePacketData(PacketBuffer buf) throws IOException {
    if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_17)) {
        buf.writeInt(this.windowId);
    } else {
        buf.writeByte(this.windowId);
        buf.writeShort(this.uid);
        buf.writeByte(this.accepted ? 1 : 0);
    }
}
```

Note: this code can be different depending on your mappings and game version, you just need to make sure
it only reads the window id and doesn't read the rest of the packet because we previously removed the 
ViaVersion handlers which would have handled the rest of the packet.

**Class: NetHandlerPlayClient.java** <br>
**Function: handleConfirmTransaction()** <br>
 
Add this code after the checkThreadAndEnqueue function call:
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_17)) {
    this.addToSendQueue(new C0FPacketConfirmTransaction(packetIn.getWindowId(), 0, false));
    return;
}
```
### SequenceId Fix for 1.19+
Add the code below to the class ``PlayerControllerMP`` / ``GameMode``:
```java
private int sequenceId;

public int getSequenceId() {
    return ++this.sequenceId;
}
```
Then replace the packet code in the functions below:

**Function: clickBlock(BlockPos loc, EnumFacing face)** <br>
**Replace: C07/CPacketPlayerDigging packet on action START_DESTROY_BLOCK** <br>
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_19)) {
    PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_19.PLAYER_ACTION, Via.getManager().getConnectionManager().getConnections().iterator().next());
    packet.write(Types.VAR_INT, C07PacketPlayerDigging.Action.START_DESTROY_BLOCK.ordinal());
    packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(loc.getX(), loc.getY(), loc.getZ()));
    packet.write(Types.BYTE, (byte) face.getIndex());
    packet.write(Types.VAR_INT, this.getSequenceId());
    packet.sendToServer(Protocol1_19To1_18_2.class);
}
```

**Function: onPlayerDamageBlock(BlockPos posBlock, EnumFacing directionFacing)** <br>
**Replace: C07/CPacketPlayerDigging packet on action START_DESTROY_BLOCK** <br>
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_19)) {
    PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_19.PLAYER_ACTION, Via.getManager().getConnectionManager().getConnections().iterator().next());
    packet.write(Types.VAR_INT, C07PacketPlayerDigging.Action.START_DESTROY_BLOCK.ordinal());
    packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(posBlock.getX(), posBlock.getY(), posBlock.getZ()));
    packet.write(Types.BYTE, (byte) directionFacing.getIndex());
    packet.write(Types.VAR_INT, this.getSequenceId());
    packet.sendToServer(Protocol1_19To1_18_2.class);
}
```
**Replace: C07/CPacketPlayerDigging packet on action STOP_DESTROY_BLOCK** <br>
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_19)) {
    PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_19.PLAYER_ACTION, Via.getManager().getConnectionManager().getConnections().iterator().next());
    packet.write(Types.VAR_INT, C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK.ordinal());
    packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(posBlock.getX(), posBlock.getY(), posBlock.getZ()));
    packet.write(Types.BYTE, (byte) directionFacing.getIndex());
    packet.write(Types.VAR_INT, this.getSequenceId());
    packet.sendToServer(Protocol1_19To1_18_2.class);
}
```

**Function: onPlayerRightClick(EntityPlayerSP player, WorldClient worldIn, ItemStack heldStack, BlockPos hitPos, EnumFacing side, Vec3 hitVec)** <br>
**Replace: C08PacketPlayerBlockPlacement/CPacketPlayerBlockPlacement packet send code** <br>
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_19)) {
    PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_19.USE_ITEM_ON, Via.getManager().getConnectionManager().getConnections().iterator().next());
    packet.write(Types.VAR_INT, 0);
    packet.write(Types.BLOCK_POSITION1_14, new BlockPosition(hitPos.getX(), hitPos.getY(), hitPos.getZ()));
    packet.write(Types.VAR_INT, side.ordinal());
    packet.write(Types.FLOAT, Float.valueOf(f)); // Change the arg according to your client code.
    packet.write(Types.FLOAT, Float.valueOf(f1));
    packet.write(Types.FLOAT, Float.valueOf(f2));
    packet.write(Types.BOOLEAN, false);
    packet.write(Types.VAR_INT, this.getSequenceId());
    packet.sendToServer(Protocol1_19To1_18_2.class);
}
```

**Function: sendUseItem(EntityPlayer playerIn, World worldIn, ItemStack itemStackIn)** <br>
**Replace: C08PacketPlayerBlockPlacement/CPacketPlayerBlockPlacement packet send code** <br>
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_19)) {
    PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_19.USE_ITEM, Via.getManager().getConnectionManager().getConnections().iterator().next());
    packet.write(Types.VAR_INT, 0);
    packet.write(Types.VAR_INT, this.getSequenceId());
    packet.sendToServer(Protocol1_19To1_18_2.class);
}
```

### ~~Client Tick Fixes for 1.21.2+~~
> **Note:** This fix is no longer needed. ViaBackwards (5.12.0+) now sends the ``CLIENT_TICK_END`` packet automatically (see [``PlayerPacketsTickTask``](https://github.com/ViaVersion/ViaBackwards/blob/master/common/src/main/java/com/viaversion/viabackwards/protocol/v1_21_2to1_21/task/PlayerPacketsTickTask.java)), so the code below is kept for reference only and should not be applied.

Insert the code below in the end of function ``runTick()`` in the class ``Minecraft``:
```java
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_2)) {
    UserConnection connection = Via.getManager().getConnectionManager().getConnections().iterator().next();
	PacketWrapper packet = PacketWrapper.create(ServerboundPackets1_21_2.CLIENT_TICK_END, null, connection);
	packet.sendToServer(Protocol1_21_2To1_21.class);
}
```

### New Attributes Fix for 26.2+
Since it's not allowed to share any minecraft source code, I have to make the *attributes* update independent from MCP.

**Please follow the steps below to apply the fix if you want :)**

``AIR_DRAG_MODIFIER``: The origin minecraft's air friction is **0.98**, check your ``LocalPlayer.java(for modern version)`` / ``EntityPlayerSP.java(for legacy version)``, ``LivingEntity.java(modern)`` / ``EntityLivingBase.java(legacy)``, ``Entity.java``,then replace all *0.98* to the new air friction.

``BOUNCINESS``: Find the code that makes player stop(delta movement is 0.0) when collided horizontally, it's most probably in ``LocalPlayer.java`` / ``EntityPlayerSP.java``, then rewrite the *Vec3 delta movement / motionXZ* which is 0.0 to the new attributes you got.

``FRICTION_MODIFIER``: Find the code that affects block friction, the origin minecraft's block friction is **0.91**, and it's most probably in ``LivingEntity.java`` / ``EntityLivingBase.java``, then replace them to the new attributes you got.

### Hypixel Join Fix
Call the ``fixHypixelLogin();`` in the ``ViaMCP`` class file

Then insert the code below in the head of ``runTick()`` function in the class ``Minecraft``:
```java
PacketWrapperImpl packet = null;
PacketWrapperImpl packetInfo = null;
int modelParts = 0;
// Hypixel only allow 1.21.4+ client to login.
if (ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_21_4)) {
	packet = (PacketWrapperImpl) PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CUSTOM_PAYLOAD, ViaMCP.INSTANCE.user);
	packet.write(Types.STRING, "minecraft:brand");
	packet.write(Types.STRING, "vanilla");
	packet.sendToServer(Protocol1_20_3To1_20_2.class);
		                    
	packetInfo = (PacketWrapperImpl) PacketWrapper.create(ServerboundConfigurationPackets1_20_2.CLIENT_INFORMATION, ViaMCP.INSTANCE.user);
	packetInfo.write(Types.STRING, Minecraft.getMinecraft().gameSettings.language.toLowerCase());
	packetInfo.write(Types.BYTE, (byte) Minecraft.getMinecraft().gameSettings.renderDistanceChunks);
	packetInfo.write(Types.VAR_INT, Minecraft.getMinecraft().gameSettings.chatVisibility.ordinal());
	packetInfo.write(Types.BOOLEAN, Minecraft.getMinecraft().gameSettings.chatColours);
		                    
	for (EnumPlayerModelParts parts : Minecraft.getMinecraft().gameSettings.getModelParts()) {
	    modelParts |= parts.getPartMask();
	}
		                    
	packetInfo.write(Types.UNSIGNED_BYTE, (short) modelParts);
	packetInfo.write(Types.VAR_INT, 1);
	packetInfo.write(Types.BOOLEAN, true);
	packetInfo.write(Types.BOOLEAN, true);
	packetInfo.sendToServer(Protocol1_20_3To1_20_2.class);
}
```

### Login Fixes for 26.4+

- Add `ViaMCP.INSTANCE.ensure264Providers();` on the line right above `p_initChannel_1_.pipeline().addLast(new MCPVLBPipeline(user));` (after `new ProtocolPipelineImpl(user)`).

> **Note:** Make sure the `SessionKeys26_4` replacement is loaded before the copy bundled in `ViaVersion-*.jar` (keep project classes first, or patch the jar); otherwise Java 8 still fails with `XDH KeyFactory not available`.

> **Note:** The `v1.21.x` tree does not provide a usable 26.4 login fix yet. Its copy still uses the 1.8.x/1.12.x MCP names (`NettyCompressionDecoder`, `NettyCompressionEncoder`, `net.minecraft.util.Session`), which do not exist under the 1.21.x official mappings; adapt it to `ClientConnection#setCompressionThreshold`, `ApiServices#sessionService` and `net.minecraft.client.User` before using it.

## Sending raw packets (e.g 1.9 interactions)
You can send raw packets with ViaMCP, you can use the following code to send raw packets:
```java
final PacketWrapper blockPlace = PacketWrapper.create(ServerboundPackets1_9.PLAYER_BLOCK_PLACEMENT, null); // Replace null with your stored UserConnection, see NetworkManager tutorial above
blockPlace.write(Type.POSITION1_8, new Position(0, 0, 0)); // Replace with the block position
blockPlace.write(Type.VAR_INT, 0); // Replace with the block face, see https://wiki.vg/index.php?title=Protocol&oldid=7617#Player_Digging
blockPlace.write(Type.VAR_INT, 0); // Replace with the hand, 0 for main hand, 1 for off hand
blockPlace.write(Type.UNSIGNED_BYTE, (short) 0); // The x pos of the crosshair, from 0 to 15 increasing from west to east
blockPlace.write(Type.UNSIGNED_BYTE, (short) 0); // The y pos of the crosshair, from 0 to 15 increasing from bottom to top
blockPlace.write(Type.UNSIGNED_BYTE, (short) 0); // The z pos of the crosshair, from 0 to 15 increasing from north to south

try {
    blockPlace.sendToServer(Protocol1_9To1_8.class); // Protocol class names are: server -> client version
} catch (Exception e) {
    // Packet sending failed
    throw new RuntimeException(e);
}
```

## Exporting Without JAR Files
This should fix most peoples issues with dependencies (usually NoClassDefFoundError or ClassNotFoundException)

- First export your client normally
- Open your client .jar file with an archive program (winrar or 7zip for example)
- Also open all libraries with the selected archive program (ViaVersion, ViaBackwards, ViaRewind and SnakeYaml)
- From ViaVersion, ViaBackwards and ViaRewind drag and drop ``assets``, ``com`` and ``us`` folders to your client .jar
- Then save and close, now your client should be working correctly ;)
