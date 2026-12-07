# Zhixue Windows Server command runner (V1.0 D5)

This adapter runs native Windows PowerShell inside **one disposable Hyper-V guest VM per test point**. Student scripts are never invoked as host processes.

## Isolation model

- The Windows runner is a dedicated Hyper-V host. It creates a new Generation 2 VM from a sealed Windows Server parent VHDX and a per-job differencing disk.
- The guest VM has **no virtual network adapter**. The host communicates with the guest through PowerShell Direct over the Hyper-V VMBus.
- Use a dedicated guest identity named ZhixueStudent. To train Windows administration, this account may be a local administrator **inside the disposable guest only**. It must not be a privileged account on the Hyper-V host.
- Setup, student script and validation script share a temporary directory in the guest and execute as separately time-limited stages.
- The VM is forcibly stopped and deleted after each test point, including timeouts and script failures. Its differencing disk and work directory are removed.
- The host API listener is HTTPS-only and requires a separate 32+ character token. The firewall must allow only the platform backend source IP.
- Use a dedicated Hyper-V host; do not run this service on a domain controller or the platform business application host.

Microsoft documents PowerShell Direct for Windows Server 2016 or later hosts and guests. The VM must be local and running, the host identity must be a Hyper-V administrator, and valid guest credentials must be supplied. It does not rely on guest network configuration. See https://learn.microsoft.com/en-us/windows-server/virtualization/hyper-v/powershell-direct.

## Supported baseline

- Host: Windows Server 2022 or 2025 with the Hyper-V role and Hyper-V PowerShell module.
- Guest: sealed Windows Server 2022/2025 Generation 2 VHDX with the guest account and required Windows roles/features installed.
- Runtime: PowerShell 7 on the Hyper-V host, elevated under a dedicated service identity.
- Guest user: ZhixueStudent, a local account in the disposable VM. It may be a local administrator inside that VM for Server-role training; it has no host privilege.
- Backend: set WINDOWS_COMMAND_RUNNER_URL to the service HTTPS endpoint and WINDOWS_COMMAND_RUNNER_TOKEN to the same independent secret.

## Prepare a sealed guest VHDX

1. Create a Windows Server 2022 or 2025 Generation 2 VM and install the roles/modules needed by the curriculum.
2. Create a local guest account named ZhixueStudent. Add it to local Administrators only inside the disposable guest if the exercises require administrative actions.
3. Remove every virtual NIC. Do not domain-join the guest. Do not place school secrets, real user credentials, certificates or production data in it.
4. Enable PowerShell Direct integration and verify the account can sign in.
5. Shut down the guest and store its VHDX in a read-only parent-image directory accessible to the runner service. Never attach the parent disk read/write to an active student job.
6. Configure a dedicated NTFS work volume for per-job differencing disks. Monitor free disk space and clean up stale job folders after host crashes.

The parent image is pre-provisioned; keep the guest account and required modules intact. Rebuild and retest it after OS patches, role/module changes or password rotation.

## HTTPS and firewall

Bind an internal-CA certificate to port 8091 using the Windows HTTP SSL certificate binding. Install the issuing CA in the backend container trust store. Configure Windows Firewall to accept TCP/8091 only from the backend source IP. Never disable TLS certificate validation or publish this endpoint to the public internet.

## Run the service

Set these protected host environment variables through an approved secret manager/service wrapper, not a checked-in .env:

- WINDOWS_RUNNER_TOKEN: independent high-entropy API token (at least 32 characters).
- WINDOWS_RUNNER_BASE_VHDX: full path to the sealed parent VHDX.
- WINDOWS_RUNNER_WORK_ROOT: dedicated volume for job VM files.
- WINDOWS_RUNNER_GUEST_USER: ZhixueStudent.
- WINDOWS_RUNNER_GUEST_PASSWORD: local guest credential.
- WINDOWS_RUNNER_HTTPS_PREFIX: e.g. https://+:8091/.

Run pwsh -NoProfile -File .\runner.ps1 under the dedicated Hyper-V host service identity. The listener serializes requests. Add throughput by provisioning additional isolated Hyper-V hosts behind an internal load balancer, not by adding concurrent VMs on one untested host.

## Example validation script

Select Windows PowerShell (Hyper-V) as the command environment.

    if (Test-Path -LiteralPath '.\result.txt') { 'OK' } else { 'MISSING' }

The VM and its state are unique to each test point. Files created by setup, student script and validation persist only within that test point's guest.

## Before go-live

GitHub Actions only parse-checks the PowerShell script and validates static isolation markers. It cannot create Hyper-V guests on GitHub-hosted runners. Before enabling Windows questions, test on a school-owned Hyper-V host: VM creation/deletion, absence of NICs, guest account privilege scope, Windows role/service exercises, timeout VM termination, host reboot, cleanup after runner crash, patch/rollback, disk exhaustion and Hyper-V security advisories.
