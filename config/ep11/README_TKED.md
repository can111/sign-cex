(C) Copyright IBM Corporation, 2023, All Rights Reserved.

EP11 TKE daemon for Linux on z Systems
======================================

The EP11 TKE daemon (EP11TKEd) is used for receiving messages from a Trusted Key
Entry (TKE) workstation and routing those messages to the specified EP11 Crypto
Express (5s/6s/7s/8s) card(s).

EP11TKEd uses the EP11 host library to communicate with EP11 CEX cards and uses
network port 50004 or 50104 to communicate with the TKE.

The TKE can use the EP11 TKE daemon to authenticate with a Linux OS user that
is part of the ep11tke linux group. The authentication can be disabled in the
EP11TKEd configuration file.

EP11TKEd uses the Linux PAM subsystem to authenticate the user. The interaction
with PAM can also be configured in a EP11TKEd specific PAM configuration file.


Stack Overview
--------------
	Trusted Key Entry
		|
	EP11 TKE daemon
		|
	EP11 Host Library
		|
	zcrypt device driver within the Linux kernel
		|
	EP11 Coprocessor (CEX5P/CEX6P/CEX7P/CEX8P).


Software requirements
---------------------

The EP11 TKE daemon requires the openSSL library in version 1.1.x, or
3.x and the PAM library (distributed under the BSD license) for secure
authentication with the TKE for the authentication process. OpenSSL versions
other than 1.1.x or 3.x are not supported.

EP11TKEd uses systemd for daemonizing and logging. If you do not use systemd
you need to do the daemonizing and routing of log messages to files yourself.

Only TKE versions equal or greater than 8.0 are supported with this version of
EP11TKEd.

The "Enhanced Password Encryption Policy" needs to be activated on the TKE
and the PKA key storage needs to be initialized.

Security notes
--------------

The EP11 TKE daemon typically runs as the ep11tke user. For the authentication
process EP11TKEd needs privileges to access the shadow file. For those cases
EP11TKEd can be either a setGID program which uses the shadow group to gain
access to the file or a setROOT program if the shadow group is not available.
EP11TKEd uses these privileges of the shadow group or of the root user
only throughout a small window during a running authentication process.
Privileges are permanently dropped if authentication is disabled in the
configuration file.

During the host package installation process the OS is checked for its
capabilities. If the shadow group is found EP11TKEd is made a setGID program,
otherwise the sticky bit for the root user is set.

If supported by your Linux distribution apparmor rules are installed and
enforced for this program.

Passwords consisting of less than 8 characters are not supported and in general
passwords must neither contain leading nor trailing spaces.

User ID maximum length was extended from 8 to 32 characters, which is supported
together with a TKE starting from version 9.2.

Configuration
-------------

### Configuration files

The EP11 TKE daemon can be configured in the following file

		/etc/ep11/ep11tked.conf

The only allowed options are:

- **CipherMode**: The two allowed values are *AES* and
*None*. *AES* is the default value. If the value *AES* is set, the service uses
the Linux PAM system to authenticate a user. The value *None* specifies that no
user authentication is executed.
If possible *AES* should **always** be used!

- **use_tls**:  Allowed values are *True* and *False*. *False* is the default
value. If this option is set True, then the EP11 TKE daemon is configured
for TLS connections. If the **use_tls** option is set *False*, the EP11 TKE
daemon uses a plain socket connection.

- **tls_version**: Specifies the required TLS version to be required at minimum.
*tls_1.2* is the default value. Allowed values are *tls_1.2* and *tls_1.3*.
This option is ignored if the option **use_tls** is set *False*.

- **key_file**: Specifies the location of the private key file that is used for
the TLS connection. This option is ignored if the option **use_tls** is set
*False*.

- **cert_file**: Specifies the location of the public TLS certificate file. This
option is ignored if the option **use_tls** is set *False*.

- **port**: Specifies the socket port to which the EP11 TKE daemon is listening.
If this option is not set, the default listener port is *50004* **use_tls** is
set *False*, or *50104* if **use_tls** is set *True*.

Note that all keywords are case-insensitive.

The authentication process can be configured in the file

		/etc/pam.d/ep11tked

See the PAM module manuals for help on editing this file.
Please be careful when changing this file as it involves the risk of
rendering the authentication useless!
The default setting is to allow any user that has a password configured and is
member of the *ep11tke* group to gain access through the EP11 TKE daemon.

An apparmor profile is installed to the /etc/apparmor.d directory and will be
activated with the reload of the apparmor daemon. This has to be done manually.

### Control the daemon

The program can be started manually by executing the following file

		/usr/sbin/ep11TKEd

This will start EP11TKEd in the running shell and not as a daemon. Log
messages will be printed to the console. This is sometimes useful for
troubleshooting, but usually EP11TKEd should be started through systemd

		systemctl start ep11TKEd

To automatically start the daemon during boot use the following command

		systemctl enable ep11TKEd

and to disable the automatic start use

		systemctl disable ep11TKEd

See the systemctl manual for help with the service manager. When using systemd
for controlling the daemon log messages are written to the systemd journal. See
the journald manual for more information.

Default daemon enablement is handled via systemd preset. See systemd.preset(5)
for details. In case the daemon is upgraded from a previous version and was
enabled, the daemon will be restarted.

If systemd is not available on your distribution you have to use other means
like nohup (see 'man nohup') if you need to start ep11TKEd as a daemon.

After a package upgrade it might be required to restart the daemon. It might
also be required to let systemd reload the systemd service file. This can be
done with
		systemctl daemon-reload

### Enabling TLS support

TKE supports a means to secure the connection to a host via TLS. If you want to
make use of this feature, perform the following steps:

1. Create a new key-pair for TLS connections.
By default, an OpenSSL self-signed certificate has been created and configured
during installation of the EP11 TKE daemon. For test and debugging purposes,
you may therefore skip this step. One way to create a TLS key pair is to invoke
the following OpenSSL command:

		sudo "openssl req -new -newkey rsa:4096 -x509 -sha256  -nodes \
		    -out /etc/ep11/.tls/MyTlsCertificate.pem --subj \
		    /CN=$HOSTNAME -keyout /etc/ep11/.tls/MyTlsKey.pem" -u ep11tke

Ensure that you have specified the server hostname in the CN setting of the
created TLS certificate, owherwise the TKE would reject using this certificate
for TLS connections.
Also, check that the owner of the generated private key file is "ep11tke", and
the permission flags for this file are 700.

2. Edit the file /etc/ep11/ep11tked.conf, review the following settings:

		cert_file <path_to_certfile>

<path_to_certfile> is for the location of the TLS certificate file. The example
above would use the value */etc/ep11/.tls/MyTlsCertificate.pem*.

		key_file <path_to_keyfile>

<path_to_keyfile> is for the location of the TLS private key file. The example
above would use the value */etc/ep11/.tls/MyTlsKey.pem*.
Further, ensure that the following options are set:

		use_tls     True

Next, restart the ep11 TKE daemon service to make the configuration changes
active.
		systemctl restart ep11TKEd

3. Receive the certificate at the TKE.
TKE supports two ways to import TLS certificates:
- Import via host access
- Import via Removable device

A. Import TLS certificate via host access:
- Login to the TKE console workplace in "Privileged Mode Access"
- Select the Task "Service Management" -> Certificate Management
- Click the menu item "Import"-> "From Remote Server"
- Specify the hostname and port number of the host, and click "OK"

B. Import TLS certificate via USB drive:
For this task, you require an empty USB stick (minimum storage size: 8 GB)
- Insert the USB stick at the TKE workstation
- Login to the TKE console workplace in "Privileged Mode Access"
- Select the Task "Service Management" -> Format Media"
- Choose the Format media type "Trusted Key Entry data"
- Continue the panel flow to format the USB drive.
- remove the USB disk from the TKE workstation.
- insert the USB disk at the host workstation
- Mount the USB drive at the host, and copy the certificate to the root
  directory of the mounted USB drive
- remove the USB stick from the remote host.
- Insert the USB stick at the TKE workstation.
- Select the Task "Service Management" -> Certificate Management
- Click the menu item "Import" -> "From Removable Media"
- Select the USB drive that you inserted, and click "OK"
- Select the filename of the certificate that you copied to the USB drive
  before.

4. In the TKE application, Create or Change a Host definition to support TLS
- In the Trusted Key Entry application, either select "Create Host", or "change
  Host".
- Ensure that the option "Enable SSL/TLS" is checked.
- Keep in mind that the recommended port for host connection is changed to
  **50104**.


### Disabling TLS support

Since version 4.0.0, the EP11 TKE daemon is configured for TLS connections by
default. That means, immediately after the daemon has been installed or updated,
the EP11 TKE daemon does no more accept plain socket connections to port 50004

If you want to disable the TLS support, the following steps are necessary:

1. Edit the file /etc/ep11/ep11tked.conf, and put a comment mark (#) before
the configuration options **use_tls** and **port**, or remove the two options.

2. restart the EP11 TKE daemon, in order to make the changes effective:
		systemctl restart ep11TKEd

Limitations
-----------

This version of the EP11 TKE daemon can not be used on an IBM zEnterprise EC12
(zEC12) system.

Please use the EP11 TKE daemon from the EP11 Host Library 1.x version for these
systems.

(C) Copyright IBM Corporation, 2023, All Rights Reserved.
