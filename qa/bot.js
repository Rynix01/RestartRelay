const mc=require('minecraft-protocol')
const c=mc.createClient({host:'127.0.0.1',port:35671,username:'RelayTest',version:'1.21.11',auth:'offline'})
c.on('packet',(p,m)=>{
 if(/keep_alive|dialog|login$|configuration|kick|disconnect|open_window|respawn/.test(m.name))console.log(new Date().toISOString(),m.name,JSON.stringify(p,(_,v)=>typeof v=='bigint'?String(v):v).slice(0,850))
 if(m.name=='position') {setTimeout(()=>c.write('player_loaded',{}),450);c.write('teleport_confirm',{teleportId:p.teleportId});c.write('position_look',{x:p.x,y:p.y,z:p.z,yaw:p.yaw,pitch:p.pitch,flags:{onGround:true,hasHorizontalCollision:false}})}
})
c.on('error',console.error)
c.on('end',x=>{console.log(x);process.exit()})

let opened=false
c.on('position',p=>{
 if(opened)return
 opened=true
 require('fs').appendFileSync('qa/b.cmds','execute at RelayTest run setblock ~1 ~ ~ minecraft:ender_chest\n')
 setTimeout(()=>c.write('block_place',{hand:0,location:{x:Math.floor(p.x)+1,y:Math.floor(p.y),z:Math.floor(p.z)},direction:4,cursorX:0,cursorY:0.5,cursorZ:0.5,insideBlock:false,worldBorderHit:false,sequence:1}),2200)
})
