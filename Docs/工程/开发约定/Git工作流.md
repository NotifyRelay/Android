# Git 工作流

<a id="git-workflow"></a>

功能开发在独立分支进行，合并到 `main` 推荐 `--no-ff` 以保留分支提交记录。`dev` 为开发主线，`main` 为发布来源。

钩子需每个克隆手动启用一次：`git config core.hooksPath .githooks`；Git 不允许钩子路径随仓库生效，换机器或重克隆后必须重跑。`pre-commit` 只跑 `ktlintFormat`；`pre-push` 先跑 `pnpm run verify-all` 再跑 `ktlintFormat`。
