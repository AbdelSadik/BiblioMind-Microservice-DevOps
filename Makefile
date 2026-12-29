# Variables requises : TFSTATE_ACCOUNT DB_PASSWORD RABBIT_PASSWORD CONFIG_PASSWORD GRAFANA_PASSWORD SLACK_WEBHOOK
.PHONY: bootstrap up destroy
bootstrap:
	az group create -n rg-tfstate -l francecentral
	az storage account create -n $(TFSTATE_ACCOUNT) -g rg-tfstate --sku Standard_LRS
	az storage container create -n tfstate --account-name $(TFSTATE_ACCOUNT)
up:
	cd terraform && terraform init -backend-config="storage_account_name=$(TFSTATE_ACCOUNT)" && terraform apply -auto-approve
	IP=$$(cd terraform && terraform output -raw public_ip) && \
	ANSIBLE_HOST_KEY_CHECKING=False ansible-playbook -i "$$IP," -u devops ansible/playbook.yml && \
	gh secret set KUBE_CONFIG < kubeconfig && gh variable set PUBLIC_IP -b "$$IP"
destroy:
	cd terraform && terraform destroy -auto-approve
