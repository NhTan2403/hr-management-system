import { Component } from 'react'
import Button from './Button'
import { FullPageMessage } from './States'

/** Lỗi không lường trước khi vẽ giao diện: hiện thông báo thay vì trang trắng. */
export default class ErrorBoundary extends Component {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  componentDidCatch(error, info) {
    console.error(error, info)
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <FullPageMessage
        title="Trang gặp sự cố"
        description="Đã có lỗi khi hiển thị trang này. Dữ liệu của bạn không bị ảnh hưởng."
        action={<Button onClick={() => window.location.reload()}>Tải lại trang</Button>}
      />
    )
  }
}
