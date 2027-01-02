"""Junta letra e logo na pagina e gera android/assets e app/ (o que o aplicativo baixa sozinho)."""
import base64,hashlib,os,re
os.chdir(os.path.dirname(os.path.abspath(__file__)))
b=lambda p,m:f'data:{m};base64,'+base64.b64encode(open(p,'rb').read()).decode()
s=open('web/index.html').read().replace('@@POSTS@@',open('web/posts.js').read()).replace('@@CARDAPIO@@',open('web/cardapio.js').read()).replace('@@MARKETING@@',open('web/marketing.js').read()+'\n'+open('web/gestao.js').read()).replace('@@ICONES@@',open('web/icones.js').read());v=re.search(r'const VERSAO=(\d+)',s)[1]
J=lambda s:s.replace('@@FONT@@',b('web/figtree.woff2','font/woff2')).replace('@@LOGO@@',b('web/logo.jpg','image/jpeg')).replace('@@PACIFICO@@',b('web/letras/pacifico.woff2','font/woff2')).replace('@@FREDOKA@@',b('web/letras/fredoka.woff2','font/woff2')).replace('@@ANTON@@',b('web/letras/anton.woff2','font/woff2')).encode()
s=J(s);K=open('web/posts.js').read();K=K[K.index('// <desenhos>'):K.index('// </desenhos>')];os.makedirs('pedir',exist_ok=True);open('pedir/index.html','wb').write(J(open('web/pedir.html').read()).replace(b'@@ARTE@@',K.encode()))
for d in('android/assets','app'):
    os.makedirs(d,exist_ok=True);open(d+'/index.html','wb').write(s)
open('app/versao.txt','w').write(f'{v} {hashlib.sha256(s).hexdigest()}\n');print('versao',v)
