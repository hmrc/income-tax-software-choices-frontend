# Vendor Data Capture Process

## Overview

The vendor data form is a spreadsheet that allows the customer (HMRC vendor management team) to capture the relevant features of a software product.

The customer will complete the spreadsheet form for each software product to be added to the Software Choices service and share that spreadsheet with the development team.

The development team will use [process_vendor.py](process_vendor.py) every Friday to extract, validate and apply the JSON data to [software-vendors.json](../../conf/software-vendors.json), and in the case of a new product, update [VendorDetails.md](vendor_data/VendorDetails.md) to include a link to the product details page for that vendor. There is a soft deadline for completion of 2pm.

**IMPORTANT**: 
- If part of an update to an existing product includes that product being renamed, this script will not work as expected, without the name being first manually updated in both [software-vendors.json](../../conf/software-vendors.json) & [VendorDetails.md](vendor_data/VendorDetails.md) before the script is run. It was not possible to make allowances for this, as some vendors have multiple products, with similar contact details, but different names. Therefore, matching on anything other than the name would cause issues with these products. Fortunately, a vendor renaming their product is comparatively rare, and involves some admin for the vendor!
- If part of the vendor update includes a vendor providing coverage for one of the new non-mandated income types, `process_vendor.py` should be updated as described in Step 6 below **after** the script has run.

Note: If a new vendor product is to be added, the script automatically assigns a new `productId` that is 3 larger than the last entry.

## Development team process

### Pre-requisites - For the first time running the script
#### Install Python 3 (Minimum version 3.10)

_Check if already installed by running the below command in Terminal:_

```terminaloutput
python3 --version
```

_If not installed, install via Homebrew:_

```terminaloutput
brew install python3
```

#### Create and activate the virtual environment

_Create the environment:_
```terminaloutput
python3 -m venv .venv            
```

_Activate the environment:_
```terminaloutput
source .venv/bin/activate 
```

#### Install the Python dependencies
```terminaloutput
python -m pip install --upgrade pip
pip install -r scripts/vendors/requirements.txt
```

### Step 0 — Activate the virtual environment
If this is not the first running the script (and the pre-requisites above were completed on a previous occasion), the virtual environment must now be activated:
```terminaloutput
source .venv/bin/activate
```

### Step 1 — Create a branch based on the task number
```terminaloutput
git checkout main

git pull

git checkout -b <branch name>  # replace with your actual task number
```

###  Step 2 — Copy the vendor `.xlsx` file(s) into the vendors folder

Copy the completed spreadsheets received from the vendor management team into `scripts/vendors/vendor_data/`. The script deletes all successfully processed `.xlsx` files from your local folder after a run, to prevent issues occurring in any future runs of the script. Skipped or errored files are kept for analysis.

### Step 3 — Check for updates to vendor names
If part of any updates to software products include products being renamed (this should be summarised on the Jira ticket), these need to be updated manually **before** running the script in **both `software-vendors.json` and `VendorDetails.md`**.

### Step 4 — Run the vendor processor script

**From the root of the project**, run the following command to process the vendor data and update the software vendor data file, `software-vendors.json`:

```terminaloutput
python3 scripts/vendors/process_vendor.py
```

The script will automatically:
- Read all `.xlsx` files in `scripts/vendors/vendor_data/`
- Extract the JSON from the Json Output sheet
- Remove any invalid control characters (e.g. accidental newlines)
- Trim leading/trailing whitespace from all fields
- Update website URLs with an `http://` protocol to ones with an `https://` protocol and attempt to validate that the URLs point to real websites
- Insert new vendors or update existing ones in `conf/software-vendors.json`
- Print a diff table of all changes made
- Print a summary of all vendors that have had filters with a `"TBC"` status removed from their data (due to a vendor from the update having the same filter `"Available"`)
- Print a summary of the filters (e.g. `"trusts-or-estates"`) that should be removed from the `TBC_FILTERS` list variable on line 20 of the script
- Print a list of vendor websites that should be checked
- Delete all `.xlsx` files in `scripts/vendors/vendor_data/` relating to updated or inserted records
- Update `scripts/vendors/VendorDetails.md` with product details page of any newly added vendors

### Step 5 — Ensure that no `.xlsx` files remain
The script should have deleted all of the `.xlsx` files in `scripts/vendors/vendor_data/`. If some remain, this suggests a problem with the script or the data.

### Step 6 — Check the terminal output
Check the terminal output to ensure that the script completed successfully and changes to vendors were as expected.

### Step 7 — Update the `TBC_FILTERS` list variable
***If your terminal output includes a summary of changes to be made to the `TBC_FILTERS` list variable,*** these changes need to be made on line 20 of `process_vendor.py`.

### Step 8 — Check the updated vendor websites
***If your terminal output includes a summary of updated vendors websites that need to be checked,*** click the links in the terminal output to ensure that the websites exist and are valid.

### Step 9 — Deactivate the virtual environment
```terminaloutput
deactivate
```
### Step 10 — Create a pull request and share it with the development team
Push your changes:
```terminaloutput
git commit -m "<title of Jira ticket>"

git pull
```
Then create a pull request either in your IDE or on GitHub, and share it with the development team (on Slack).

### Step 11 — Merge and monitor Jenkins
After approval of the PR, monitor the Jenkins pipeline [here](https://build.tax.service.gov.uk/job/MTD%20ITSA%20Sign%20Up%20and%20Software%20Choices/job/Software%20Choices/job/income-tax-software-choices-frontend-pipeline/).

### Step 12 — Deploy to Production and inform the team
After completion of the Jenkins pipeline, deploy the latest version of the service to Production [here](https://catalogue.tax.service.gov.uk/deploy-service?serviceName=income-tax-software-choices-frontend). Wait for a 'Success' message, then inform the wider Software Choices team of the deployment (on Slack), and move the Jira ticket to 'Done'.

## Template Update process

The spreadsheet form contains a series of hidden columns on both the Data and Json Output tabs.
The Data tab will need to have any new filters added as new rows and the appropriate filter name associated with that row. Provided the formula are copied to the correct row then the new filter should be reflected in the output.

It is recommended that the person updating the spreadsheet form should have a good understanding of how the form works and how the filters are applied to ensure that the correct data is being captured and outputted. It is also recommended that the person updating the spreadsheet form should have a good understanding of Excel!

The passwords to unprotect the spreadsheet tabs can be obtained from a current member of the development team.

The vendor data capture spreadsheet are versioned for the benefit of the customer [here](spreadsheet_form_versions). Please copy the latest one and create a new version to avoid confusion.