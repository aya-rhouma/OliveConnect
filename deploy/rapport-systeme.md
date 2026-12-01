# Relevé système OliveConnect

Généré le 01/12/2026 23:46 sur `LAPTOP-U2DTGAP7`.

## Système

**Distribution et noyau**

```
Ubuntu 24.04.4 LTS
6.18.58.1-microsoft-standard-WSL2
```


## Nginx

**Version**

```
nginx version: nginx/1.24.0 (Ubuntu)
```

**Test de la configuration**

```
nginx: the configuration file /etc/nginx/nginx.conf syntax is ok
nginx: configuration file /etc/nginx/nginx.conf test is successful
```

**Service**

```
active
```


## Comptes Linux avec un shell de connexion

**Comptes (nom, uid, shell)**

```
root (uid 0) shell /bin/bash
marwen (uid 1000) shell /bin/bash
postgres (uid 105) shell /bin/bash
```

**Membres du groupe sudo (administrateurs)**

```
marwen
```

**Clés SSH autorisées par compte (nombre de lignes seulement)**

```
```


## Permissions des fichiers de l'application

**Propriétaire et droits**

```
drwxr-xr-x www-data:www-data /var/www/oliveconnect
-rw-r--r-- root:root /etc/nginx/sites-available/oliveconnect
drwxr-xr-x root:root /etc/nginx/ssl
-rw-r----- root:www-data /etc/nginx/ssl/localhost-key.pem
-rwxr-xr-x root:www-data /etc/nginx/ssl/localhost.pem
drwxr-xr-x root:adm /var/log/nginx
```

**Un fichier du site (exemple)**

```
-rwxr-xr-x www-data:www-data /var/www/oliveconnect/index.html
```


## SSH

**Empreintes des clés du serveur (clés publiques)**

```
```

Paramètres SSH effectifs : relancer avec sudo.

## Ports en écoute

**TCP en écoute (processus visibles avec sudo)**

```
State  Recv-Q Send-Q  Local Address:Port Peer Address:PortProcess                                                                                                                                                                                                                                                                                                                         
LISTEN 0      4096    127.0.0.53%lo:53        0.0.0.0:*    users:(("systemd-resolve",pid=185,fd=15))                                                                                                                                                                                                                                                                                      
LISTEN 0      511           0.0.0.0:80        0.0.0.0:*    users:(("nginx",pid=1098,fd=5),("nginx",pid=1097,fd=5),("nginx",pid=1096,fd=5),("nginx",pid=1095,fd=5),("nginx",pid=1094,fd=5),("nginx",pid=1093,fd=5),("nginx",pid=1092,fd=5),("nginx",pid=1090,fd=5),("nginx",pid=1089,fd=5),("nginx",pid=1088,fd=5),("nginx",pid=1087,fd=5),("nginx",pid=1086,fd=5),("nginx",pid=1085,fd=5))
LISTEN 0      511           0.0.0.0:443       0.0.0.0:*    users:(("nginx",pid=1098,fd=7),("nginx",pid=1097,fd=7),("nginx",pid=1096,fd=7),("nginx",pid=1095,fd=7),("nginx",pid=1094,fd=7),("nginx",pid=1093,fd=7),("nginx",pid=1092,fd=7),("nginx",pid=1090,fd=7),("nginx",pid=1089,fd=7),("nginx",pid=1088,fd=7),("nginx",pid=1087,fd=7),("nginx",pid=1086,fd=7),("nginx",pid=1085,fd=7))
LISTEN 0      1000   10.255.255.254:53        0.0.0.0:*                                                                                                                                                                                                                                                                                                                                   
LISTEN 0      200         127.0.0.1:5432      0.0.0.0:*    users:(("postgres",pid=314,fd=6))                                                                                                                                                                                                                                                                                              
LISTEN 0      4096       127.0.0.54:53        0.0.0.0:*    users:(("systemd-resolve",pid=185,fd=17))                                                                                                                                                                                                                                                                                      
LISTEN 0      511              [::]:80           [::]:*    users:(("nginx",pid=1098,fd=6),("nginx",pid=1097,fd=6),("nginx",pid=1096,fd=6),("nginx",pid=1095,fd=6),("nginx",pid=1094,fd=6),("nginx",pid=1093,fd=6),("nginx",pid=1092,fd=6),("nginx",pid=1090,fd=6),("nginx",pid=1089,fd=6),("nginx",pid=1088,fd=6),("nginx",pid=1087,fd=6),("nginx",pid=1086,fd=6),("nginx",pid=1085,fd=6))
LISTEN 0      511              [::]:443          [::]:*    users:(("nginx",pid=1098,fd=8),("nginx",pid=1097,fd=8),("nginx",pid=1096,fd=8),("nginx",pid=1095,fd=8),("nginx",pid=1094,fd=8),("nginx",pid=1093,fd=8),("nginx",pid=1092,fd=8),("nginx",pid=1090,fd=8),("nginx",pid=1089,fd=8),("nginx",pid=1088,fd=8),("nginx",pid=1087,fd=8),("nginx",pid=1086,fd=8),("nginx",pid=1085,fd=8))
```


## Pare-feu

**UFW**

```
Status: active
Logging: on (low)
Default: deny (incoming), allow (outgoing), disabled (routed)
New profiles: skip

To                         Action      From
--                         ------      ----
80,443/tcp (Nginx Full)    ALLOW IN    Anywhere                  
22/tcp                     ALLOW IN    127.0.0.1                  # membre 1 (exemple local)
80,443/tcp (Nginx Full (v6)) ALLOW IN    Anywhere (v6)             

```

